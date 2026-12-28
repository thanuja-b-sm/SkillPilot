package com.skillpilot.okb;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.service.okb.OkbImportReport;
import com.skillpilot.service.okb.OkbSourceImportService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class OkbSourceImportServiceH2Test {

    @Autowired private OkbSourceImportService importService;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private ObjectMapper objectMapper;

    @TempDir Path tempDir;

    private String sha256(Path file) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] bytes = md.digest(Files.readAllBytes(file));
        return HexFormat.of().formatHex(bytes).toUpperCase(Locale.ROOT);
    }

    private Path writeSyntheticRelease(String name, String provider, String version, String validationStatus, boolean corruptChecksum) throws Exception {
        Path dir = tempDir.resolve(name);
        Files.createDirectories(dir);
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        Path occ = dir.resolve("occupations.jsonl");
        Files.writeString(occ,
                objectMapper.writeValueAsString(Map.of(
                        "external_id", "occ-" + suffix,
                        "preferred_label", "Software Developer",
                        "source_file", "occupations_en.csv",
                        "source_row_number", 2,
                        "resolution_status", "CANONICALIZED",
                        "source_modified_at", "2025-11-26T10:00:00Z"
                )) + "\n", StandardCharsets.UTF_8);

        Path con = dir.resolve("concepts.jsonl");
        Files.writeString(con,
                objectMapper.writeValueAsString(Map.of(
                        "external_id", "con-" + suffix,
                        "preferred_label", "SQL",
                        "concept_kind", "KNOWLEDGE",
                        "is_digital_skill", true,
                        "source_file", "skills_en.csv",
                        "source_row_number", 2,
                        "resolution_status", "CANONICALIZED"
                )) + "\n", StandardCharsets.UTF_8);

        Path ocr = dir.resolve("occupation_concept_relationships.jsonl");
        Map<String, Object> rel = new LinkedHashMap<>();
        rel.put("source_occ_external_id", "occ-" + suffix);
        rel.put("source_concept_external_id", "con-" + suffix);
        rel.put("relation_type", "ESSENTIAL");
        rel.put("onet_importance", "4.50");
        rel.put("onet_level", "0.00"); // explicit zero must stay 0.00, not null
        Files.writeString(ocr, objectMapper.writeValueAsString(rel) + "\n", StandardCharsets.UTF_8);

        Path ccr = dir.resolve("concept_concept_relationships.jsonl");
        Files.writeString(ccr,
                objectMapper.writeValueAsString(Map.of(
                        "from_concept_external_id", "con-" + suffix,
                        "to_concept_external_id", "urn:skillgroup:not-in-concepts",
                        "relation_type", "BROADER_THAN"
                )) + "\n", StandardCharsets.UTF_8);

        Path audit = dir.resolve("raw_duplicate_audit.jsonl");
        Files.writeString(audit,
                objectMapper.writeValueAsString(Map.of(
                        "source_file", "skills_en.csv",
                        "source_row_number", 3,
                        "entity_kind", "CONCEPT",
                        "external_id", "con-" + suffix,
                        "payload_sha256", "A".repeat(64),
                        "resolution_status", "IDENTICAL_DUPLICATE",
                        "resolution_rationale", "modifiedDate-only difference"
                )) + "\n", StandardCharsets.UTF_8);

        Path srp = dir.resolve("source_riasec_profiles.jsonl");
        Map<String, Object> ria = new LinkedHashMap<>();
        ria.put("source_occ_external_id", "occ-" + suffix);
        ria.put("r_score", "2.10");
        ria.put("i_score", "6.20");
        ria.put("a_score", null); // missing must stay NULL
        ria.put("s_score", "0.00"); // zero must stay 0.00
        ria.put("e_score", "2.40");
        ria.put("c_score", "4.80");
        ria.put("scale_name", "OI");
        ria.put("date_updated", "02/2026");
        Files.writeString(srp, objectMapper.writeValueAsString(ria) + "\n", StandardCharsets.UTF_8);

        List<Map<String, Object>> outputs = new ArrayList<>();
        for (Path p : List.of(occ, con, ocr, ccr, audit, srp)) {
            String h = corruptChecksum && p.equals(occ) ? "0".repeat(64) : sha256(p);
            outputs.add(Map.of("filename", p.getFileName().toString(), "sha256", h, "size_bytes", Files.size(p)));
        }

        Map<String, Object> manifest = Map.of(
                "provider", provider,
                "release_version", version,
                "validation_summary", Map.of("overall_status", validationStatus),
                "output_files", outputs
        );
        Files.writeString(dir.resolve("manifest.json"), objectMapper.writeValueAsString(manifest), StandardCharsets.UTF_8);
        return dir;
    }

    @Test
    void rejectsChecksumMismatchAndFailValidationStatus() throws Exception {
        Path badHash = writeSyntheticRelease("bad-hash", "ESCO", "t-badhash", "PASS", true);
        assertThatThrownBy(() -> importService.importDataset(badHash, false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SHA-256 mismatch");

        Path failVal = writeSyntheticRelease("fail-val", "ONET", "t-failval", "FAIL", false);
        assertThatThrownBy(() -> importService.importDataset(failVal, false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FAIL");
    }

    @Test
    void dryRunLiveImportIdempotencyMissingVsZeroAndUnresolvedPreserved() throws Exception {
        Path dir = writeSyntheticRelease("valid", "TEST_PROV", "1.0-" + UUID.randomUUID().toString().substring(0, 6), "WARNING", false);

        // 1. Dry-run writes zero rows
        OkbImportReport dry = importService.importDataset(dir, true);
        assertThat(dry.getStatus()).isEqualTo("DRY_RUN_OK");
        assertThat(dry.isChecksumsVerified()).isTrue();
        assertThat(dry.getUnresolved().get("concept_concept_taxonomy_group_refs")).isEqualTo(1L);
        Integer dryRelCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_dataset_releases WHERE id = ?", Integer.class, dry.getReleaseId());
        assertThat(dryRelCount).isZero();

        // 2. Live import succeeds & preserves zero vs null + unresolved taxonomy row + audit duplicate
        OkbImportReport live = importService.importDataset(dir, false);
        assertThat(live.getStatus()).isEqualTo("COMPLETED");
        assertThat(live.isReferentialIntegrityOk()).isTrue();
        assertThat(live.getDbCounts().get("okb_source_occupations")).isEqualTo(1L);
        assertThat(live.getDbCounts().get("okb_source_concepts")).isEqualTo(1L);
        assertThat(live.getDbCounts().get("okb_source_occ_concept_rels")).isEqualTo(1L);
        assertThat(live.getDbCounts().get("okb_source_riasec_profiles")).isEqualTo(1L);
        assertThat(live.getDbCounts().get("okb_raw_source_records")).isEqualTo(5L); // occ + con + audit + unresolved ccr + riasec

        // Verify zero vs null in RIASEC
        Map<String, Object> riaRow = jdbcTemplate.queryForMap(
                "SELECT a_score, s_score, i_score FROM okb_source_riasec_profiles WHERE release_id = ?", live.getReleaseId());
        assertThat(riaRow.get("a_score")).isNull();
        assertThat(new BigDecimal(riaRow.get("s_score").toString())).isEqualByComparingTo("0.00");
        assertThat(new BigDecimal(riaRow.get("i_score").toString())).isEqualByComparingTo("6.20");

        // Verify zero preserved in onet_level
        Map<String, Object> ocrRow = jdbcTemplate.queryForMap(
                "SELECT onet_importance, onet_level FROM okb_source_occ_concept_rels WHERE release_id = ?", live.getReleaseId());
        assertThat(new BigDecimal(ocrRow.get("onet_importance").toString())).isEqualByComparingTo("4.50");
        assertThat(new BigDecimal(ocrRow.get("onet_level").toString())).isEqualByComparingTo("0.00");

        // 3. Repeated import is idempotent (ALREADY_IMPORTED, zero duplicates)
        OkbImportReport rerun = importService.importDataset(dir, false);
        assertThat(rerun.getStatus()).isEqualTo("ALREADY_IMPORTED");
        assertThat(rerun.isAlreadyImported()).isTrue();
        assertThat(rerun.getAlreadyExisting()).isEqualTo(live.getDbCounts());
    }

    @Test
    void midImportFailureRollsBackAtomicallyAndRecoversCleanlyOnRetry() throws Exception {
        String ver = "rec-" + UUID.randomUUID().toString().substring(0, 6);
        Path dir = writeSyntheticRelease("rollback", "TEST_REC", ver, "PASS", false);

        // Inject malformed JSON into occupation_concept_relationships.jsonl AFTER occupations/concepts exist,
        // and update manifest checksum so preflight passes and failure occurs mid-transaction.
        Path ocr = dir.resolve("occupation_concept_relationships.jsonl");
        String originalOcr = Files.readString(ocr, StandardCharsets.UTF_8);
        Path manifestPath = dir.resolve("manifest.json");
        String originalManifest = Files.readString(manifestPath, StandardCharsets.UTF_8);

        Files.writeString(ocr, "{NOT-VALID-JSON\n", StandardCharsets.UTF_8);
        com.fasterxml.jackson.databind.node.ObjectNode mNode =
                (com.fasterxml.jackson.databind.node.ObjectNode) objectMapper.readTree(originalManifest);
        for (com.fasterxml.jackson.databind.JsonNode f : mNode.path("output_files")) {
            if ("occupation_concept_relationships.jsonl".equals(f.path("filename").asText())) {
                ((com.fasterxml.jackson.databind.node.ObjectNode) f).put("sha256", sha256(ocr));
            }
        }
        Files.writeString(manifestPath, objectMapper.writeValueAsString(mNode), StandardCharsets.UTF_8);

        // Attempt 1: MUST fail and roll back ALL rows (no partial release or orphan entities)
        assertThatThrownBy(() -> importService.importDataset(dir, false))
                .isInstanceOf(RuntimeException.class);

        Integer relAfterFail = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_dataset_releases WHERE provider = 'TEST_REC' AND version = ?",
                Integer.class, ver);
        Integer occAfterFail = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_source_occupations WHERE release_id IN (SELECT id FROM okb_dataset_releases WHERE provider = 'TEST_REC' AND version = ?)",
                Integer.class, ver);
        assertThat(relAfterFail).isZero();
        assertThat(occAfterFail).isZero();

        // Attempt 2: Restore valid file & manifest -> MUST recover cleanly to COMPLETED
        Files.writeString(ocr, originalOcr, StandardCharsets.UTF_8);
        Files.writeString(manifestPath, originalManifest, StandardCharsets.UTF_8);

        OkbImportReport recovered = importService.importDataset(dir, false);
        assertThat(recovered.getStatus()).isEqualTo("COMPLETED");
        assertThat(recovered.isReferentialIntegrityOk()).isTrue();
        assertThat(recovered.getDbCounts().get("okb_source_occupations")).isEqualTo(1L);
        assertThat(recovered.getDbCounts().get("okb_source_concepts")).isEqualTo(1L);
        assertThat(recovered.getDbCounts().get("okb_source_occ_concept_rels")).isEqualTo(1L);
    }

    @Test
    void sameProviderAndVersionWithDifferentChecksumCreatesDistinctRelease() throws Exception {
        String ver = "chk-" + UUID.randomUUID().toString().substring(0, 6);
        Path dir1 = writeSyntheticRelease("chk-1", "TEST_CHK", ver, "PASS", false);
        Path dir2 = writeSyntheticRelease("chk-2", "TEST_CHK", ver, "PASS", false);

        OkbImportReport r1 = importService.importDataset(dir1, false);
        OkbImportReport r2 = importService.importDataset(dir2, false);

        assertThat(r1.getStatus()).isEqualTo("COMPLETED");
        assertThat(r2.getStatus()).isEqualTo("COMPLETED");
        assertThat(r2.isAlreadyImported()).isFalse();
        assertThat(r2.getReleaseChecksum()).isNotEqualTo(r1.getReleaseChecksum());
        assertThat(r2.getReleaseId()).isNotEqualTo(r1.getReleaseId());
    }
}
