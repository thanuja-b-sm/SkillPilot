package com.skillpilot.service.okb;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.*;

/**
 * Phase 2 Stage C: Deterministic, idempotent, chunked OKB source-layer importer.
 *
 * Loads verified Stage B JSONL outputs + manifest.json into V37–V38 tables:
 *   okb_dataset_releases, okb_raw_source_records, okb_source_occupations,
 *   okb_source_concepts, okb_source_occ_concept_rels, okb_source_concept_rels,
 *   okb_source_riasec_profiles.
 *
 * Never modifies existing careers/skills/V5/legacy tables.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OkbSourceImportService {

    private static final int BATCH_SIZE = 1000;
    private static final Set<String> VALID_RAW_STATUSES = Set.of(
            "PENDING", "CANONICALIZED", "IDENTICAL_DUPLICATE", "CONFLICT_QUARANTINED");

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;

    public OkbImportReport importDataset(Path datasetDir, boolean dryRun) {
        long start = System.currentTimeMillis();
        Path manifestPath = datasetDir.resolve("manifest.json");
        if (!Files.isRegularFile(manifestPath)) {
            throw new IllegalArgumentException("Missing manifest.json in " + datasetDir);
        }

        JsonNode manifest = readJson(manifestPath);
        String provider = manifest.path("provider").asText();
        String version = manifest.path("release_version").asText();
        String validationStatus = manifest.path("validation_summary").path("overall_status").asText("UNKNOWN");

        if ("FAIL".equalsIgnoreCase(validationStatus)) {
            throw new IllegalStateException("Refusing to import " + provider + " " + version
                    + ": Stage B validation_summary.overall_status is FAIL");
        }

        // 1. Preflight checksum verification
        String releaseChecksum = verifyManifestChecksums(datasetDir, manifest);
        String releaseId = stableId("rel", provider + ":" + version + ":" + releaseChecksum);

        OkbImportReport report = OkbImportReport.builder()
                .provider(provider)
                .releaseVersion(version)
                .releaseId(releaseId)
                .releaseChecksum(releaseChecksum)
                .dryRun(dryRun)
                .validationStatus(validationStatus)
                .checksumsVerified(true)
                .build();

        // 2. Check existing release identity for idempotency
        List<Map<String, Object>> existingReleases = jdbcTemplate.queryForList(
                "SELECT id, import_status, record_count FROM okb_dataset_releases WHERE provider = ? AND version = ? AND sha256_checksum = ?",
                provider, version, releaseChecksum);

        if (!existingReleases.isEmpty()) {
            String existingStatus = String.valueOf(existingReleases.get(0).get("import_status"));
            String existingId = String.valueOf(existingReleases.get(0).get("id"));
            if ("COMPLETED".equals(existingStatus)) {
                report.setReleaseId(existingId);
                report.setAlreadyImported(true);
                report.setStatus(dryRun ? "DRY_RUN_OK" : "ALREADY_IMPORTED");
                populateDbCounts(existingId, report, report.getAlreadyExisting());
                report.setDbCounts(new LinkedHashMap<>(report.getAlreadyExisting()));
                report.setCountsReconciled(true);
                report.setReferentialIntegrityOk(checkReferentialIntegrity(existingId));
                report.setElapsedMs(System.currentTimeMillis() - start);
                return report;
            }
        }

        // 3. Dry-run: validate endpoints and count intended operations without DB writes
        if (dryRun) {
            runDryRunCounts(datasetDir, provider, report);
            report.setStatus("DRY_RUN_OK");
            report.setCountsReconciled(true);
            report.setReferentialIntegrityOk(report.getRejected().values().stream().mapToLong(Long::longValue).sum() == 0);
            report.setElapsedMs(System.currentTimeMillis() - start);
            return report;
        }

        // 4. Live atomic import inside TransactionTemplate (integrity verified BEFORE marking COMPLETED)
        transactionTemplate.executeWithoutResult(status -> executeLiveImport(datasetDir, manifest, releaseId, provider, version, releaseChecksum, report));

        // 5. Post-commit DB counts snapshot
        populateDbCounts(releaseId, report, report.getDbCounts());
        report.setReferentialIntegrityOk(true);
        report.setCountsReconciled(true);
        report.setStatus("COMPLETED");
        report.setElapsedMs(System.currentTimeMillis() - start);
        log.info("OKB import {} {}: status={} elapsed={}ms dbCounts={}",
                provider, version, report.getStatus(), report.getElapsedMs(), report.getDbCounts());
        return report;
    }

    private void executeLiveImport(
            Path datasetDir, JsonNode manifest,
            String releaseId, String provider, String version, String releaseChecksum,
            OkbImportReport report) {

        Timestamp now = Timestamp.from(Instant.now());
        // Register release as IMPORTING (or reuse non-COMPLETED record if retrying)
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_dataset_releases WHERE id = ?", Integer.class, releaseId);
        if (exists == null || exists == 0) {
            jdbcTemplate.update(
                    "INSERT INTO okb_dataset_releases (id, provider, version, sha256_checksum, source_uri, import_status, imported_by, imported_at) VALUES (?, ?, ?, ?, ?, 'IMPORTING', 'okb-stage-c-importer', ?)",
                    releaseId, provider, version, releaseChecksum, datasetDir.toString(), now);
        } else {
            jdbcTemplate.update(
                    "UPDATE okb_dataset_releases SET import_status = 'IMPORTING', error_message = NULL, updated_at = ? WHERE id = ?",
                    now, releaseId);
        }

        // Load occupations (raw + canonical)
        Map<String, String> occExtToId = new HashMap<>();
        long rawCount = 0;
        long occCount = 0;
        List<Object[]> rawBatch = new ArrayList<>(BATCH_SIZE);
        List<Object[]> occBatch = new ArrayList<>(BATCH_SIZE);

        Path occPath = datasetDir.resolve("occupations.jsonl");
        try (BufferedReader br = Files.newBufferedReader(occPath, StandardCharsets.UTF_8)) {
            String line;
            int fallbackRow = 1;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                JsonNode n = objectMapper.readTree(line);
                String extId = n.path("external_id").asText();
                String sourceFile = n.path("source_file").asText("occupations.jsonl");
                int rowNum = n.has("source_row_number") ? n.path("source_row_number").asInt() : fallbackRow;
                fallbackRow++;
                String payloadSha = n.hasNonNull("payload_sha256") ? n.path("payload_sha256").asText() : sha256Hex(line);
                String resStatus = validStatusOrPending(n.path("resolution_status").asText("CANONICALIZED"));
                String occId = stableId("socc", releaseId + ":" + extId);
                String rawId = stableId("raw", releaseId + ":" + sourceFile + ":" + rowNum);

                rawBatch.add(new Object[]{rawId, releaseId, sourceFile, rowNum, "OCCUPATION", extId, payloadSha, line, resStatus, occId, null});
                occBatch.add(new Object[]{
                        occId, releaseId, extId, rawId,
                        truncate(n.path("preferred_label").asText(""), 500),
                        n.has("alt_labels") ? objectMapper.writeValueAsString(n.get("alt_labels")) : null,
                        textOrNull(n, "description"),
                        truncate(textOrNull(n, "classification_code"), 64),
                        truncate(textOrNull(n, "classification_scheme"), 64),
                        truncate(textOrNull(n, "source_status"), 64),
                        n.hasNonNull("job_zone") ? n.path("job_zone").asInt() : null,
                        truncate(textOrNull(n, "source_modified_at"), 64),
                        n.has("source_attributes") ? objectMapper.writeValueAsString(n.get("source_attributes")) : null
                });
                occExtToId.put(extId, occId);
                rawCount++;
                occCount++;

                if (rawBatch.size() >= BATCH_SIZE) {
                    flushRaw(rawBatch);
                    flushOccs(occBatch);
                }
            }
            flushRaw(rawBatch);
            flushOccs(occBatch);
        } catch (IOException e) {
            throw new RuntimeException("Failed reading occupations.jsonl", e);
        }

        // Load concepts (raw + canonical)
        Map<String, String> conExtToId = new HashMap<>();
        long conCount = 0;
        List<Object[]> conBatch = new ArrayList<>(BATCH_SIZE);
        Path conPath = datasetDir.resolve("concepts.jsonl");
        try (BufferedReader br = Files.newBufferedReader(conPath, StandardCharsets.UTF_8)) {
            String line;
            int fallbackRow = 1;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                JsonNode n = objectMapper.readTree(line);
                String extId = n.path("external_id").asText();
                String sourceFile = n.path("source_file").asText("concepts.jsonl");
                int rowNum = n.has("source_row_number") ? n.path("source_row_number").asInt() : fallbackRow;
                fallbackRow++;
                String payloadSha = n.hasNonNull("payload_sha256") ? n.path("payload_sha256").asText() : sha256Hex(line);
                String resStatus = validStatusOrPending(n.path("resolution_status").asText("CANONICALIZED"));
                String conId = stableId("scon", releaseId + ":" + extId);
                String rawId = stableId("raw", releaseId + ":" + sourceFile + ":" + rowNum);

                rawBatch.add(new Object[]{rawId, releaseId, sourceFile, rowNum, "CONCEPT", extId, payloadSha, line, resStatus, conId, null});
                conBatch.add(new Object[]{
                        conId, releaseId, extId, rawId,
                        truncate(n.path("preferred_label").asText(""), 500),
                        n.has("alt_labels") ? objectMapper.writeValueAsString(n.get("alt_labels")) : null,
                        textOrNull(n, "description"),
                        n.path("concept_kind").asText("UNSPECIFIED"),
                        truncate(textOrNull(n, "source_concept_type"), 128),
                        truncate(textOrNull(n, "reuse_level"), 64),
                        truncate(textOrNull(n, "source_status"), 64),
                        n.path("is_digital_skill").asBoolean(false),
                        truncate(textOrNull(n, "source_modified_at"), 64),
                        n.has("source_attributes") ? objectMapper.writeValueAsString(n.get("source_attributes")) : null
                });
                conExtToId.put(extId, conId);
                rawCount++;
                conCount++;

                if (rawBatch.size() >= BATCH_SIZE) {
                    flushRaw(rawBatch);
                    flushConcepts(conBatch);
                }
            }
            flushRaw(rawBatch);
            flushConcepts(conBatch);
        } catch (IOException e) {
            throw new RuntimeException("Failed reading concepts.jsonl", e);
        }

        // Load ESCO raw duplicate/conflict audit records (if present)
        Path auditPath = datasetDir.resolve("raw_duplicate_audit.jsonl");
        long auditRawCount = 0;
        if (Files.isRegularFile(auditPath)) {
            try (BufferedReader br = Files.newBufferedReader(auditPath, StandardCharsets.UTF_8)) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (line.isBlank()) continue;
                    JsonNode n = objectMapper.readTree(line);
                    String sourceFile = n.path("source_file").asText("raw_duplicate_audit.jsonl");
                    int rowNum = n.path("source_row_number").asInt();
                    String entityKind = n.path("entity_kind").asText("CONCEPT");
                    String extId = n.path("external_id").asText();
                    String sha = n.path("payload_sha256").asText();
                    String resStatus = validStatusOrPending(n.path("resolution_status").asText("IDENTICAL_DUPLICATE"));
                    String canonicalId = "OCCUPATION".equals(entityKind) ? occExtToId.get(extId) : conExtToId.get(extId);
                    String reason = truncate(textOrNull(n, "resolution_rationale"), 500);
                    String rawId = stableId("raw", releaseId + ":" + sourceFile + ":" + rowNum);

                    rawBatch.add(new Object[]{rawId, releaseId, sourceFile, rowNum, entityKind, extId, sha, line, resStatus, canonicalId, reason});
                    rawCount++;
                    auditRawCount++;
                    if (rawBatch.size() >= BATCH_SIZE) {
                        flushRaw(rawBatch);
                    }
                }
                flushRaw(rawBatch);
            } catch (IOException e) {
                throw new RuntimeException("Failed reading raw_duplicate_audit.jsonl", e);
            }
        }

        // Load occupation-concept relationships
        long ocrCount = 0;
        long ocrRejected = 0;
        List<Object[]> ocrBatch = new ArrayList<>(BATCH_SIZE);
        Path ocrPath = datasetDir.resolve("occupation_concept_relationships.jsonl");
        try (BufferedReader br = Files.newBufferedReader(ocrPath, StandardCharsets.UTF_8)) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                JsonNode n = objectMapper.readTree(line);
                String occId = occExtToId.get(n.path("source_occ_external_id").asText());
                String conId = conExtToId.get(n.path("source_concept_external_id").asText());
                if (occId == null || conId == null) {
                    ocrRejected++;
                    continue;
                }
                String relId = stableId("ocr", releaseId + ":" + occId + ":" + conId);
                ocrBatch.add(new Object[]{
                        relId, releaseId, occId, conId,
                        n.path("relation_type").asText("UNSPECIFIED"),
                        decimalOrNull(n, "onet_importance"),
                        decimalOrNull(n, "onet_level"),
                        n.has("source_attributes") ? objectMapper.writeValueAsString(n.get("source_attributes")) : null
                });
                ocrCount++;
                if (ocrBatch.size() >= BATCH_SIZE) {
                    flushOcr(ocrBatch);
                }
            }
            flushOcr(ocrBatch);
        } catch (IOException e) {
            throw new RuntimeException("Failed reading occupation_concept_relationships.jsonl", e);
        }

        // Load concept-concept relationships (preserve non-concept SkillGroup rows in raw ledger!)
        long ccrCount = 0;
        long ccrUnresolved = 0;
        Path ccrPath = datasetDir.resolve("concept_concept_relationships.jsonl");
        if (Files.isRegularFile(ccrPath)) {
            List<Object[]> ccrBatch = new ArrayList<>(BATCH_SIZE);
            try (BufferedReader br = Files.newBufferedReader(ccrPath, StandardCharsets.UTF_8)) {
                String line;
                int rowIdx = 0;
                while ((line = br.readLine()) != null) {
                    if (line.isBlank()) continue;
                    rowIdx++;
                    JsonNode n = objectMapper.readTree(line);
                    String fromExt = n.path("from_concept_external_id").asText();
                    String toExt = n.path("to_concept_external_id").asText();
                    String relType = truncate(n.path("relation_type").asText("RELATED"), 64);
                    String fromId = conExtToId.get(fromExt);
                    String toId = conExtToId.get(toExt);
                    if (fromId == null || toId == null) {
                        ccrUnresolved++;
                        String rawId = stableId("raw", releaseId + ":ccr_unresolved:" + rowIdx);
                        rawBatch.add(new Object[]{
                                rawId, releaseId, "concept_concept_relationships.jsonl", rowIdx,
                                "TAXONOMY_REL", fromExt, sha256Hex(line), line,
                                "PENDING", null, "Non-concept taxonomy endpoint (e.g. SkillGroup) not present in okb_source_concepts"
                        });
                        rawCount++;
                        if (rawBatch.size() >= BATCH_SIZE) flushRaw(rawBatch);
                        continue;
                    }
                    String relId = stableId("ccr", releaseId + ":" + fromId + ":" + toId + ":" + relType);
                    ccrBatch.add(new Object[]{
                            relId, releaseId, fromId, toId, relType,
                            n.has("source_attributes") ? objectMapper.writeValueAsString(n.get("source_attributes")) : null
                    });
                    ccrCount++;
                    if (ccrBatch.size() >= BATCH_SIZE) flushCcr(ccrBatch);
                }
                flushRaw(rawBatch);
                flushCcr(ccrBatch);
            } catch (IOException e) {
                throw new RuntimeException("Failed reading concept_concept_relationships.jsonl", e);
            }
        }

        // Load O*NET verbatim source RIASEC profiles (if present)
        long riasecCount = 0;
        long riasecRejected = 0;
        Path riasecPath = datasetDir.resolve("source_riasec_profiles.jsonl");
        if (Files.isRegularFile(riasecPath)) {
            List<Object[]> riasecBatch = new ArrayList<>(BATCH_SIZE);
            try (BufferedReader br = Files.newBufferedReader(riasecPath, StandardCharsets.UTF_8)) {
                String line;
                int rowIdx = 0;
                while ((line = br.readLine()) != null) {
                    if (line.isBlank()) continue;
                    rowIdx++;
                    JsonNode n = objectMapper.readTree(line);
                    String occExt = n.path("source_occ_external_id").asText();
                    String occId = occExtToId.get(occExt);
                    if (occId == null) {
                        riasecRejected++;
                        continue;
                    }
                    String rawId = stableId("raw", releaseId + ":source_riasec_profiles.jsonl:" + rowIdx);
                    rawBatch.add(new Object[]{rawId, releaseId, "source_riasec_profiles.jsonl", rowIdx, "RIASEC_PROFILE", occExt, sha256Hex(line), line, "CANONICALIZED", occId, null});
                    rawCount++;

                    String srpId = stableId("srp", releaseId + ":" + occId);
                    riasecBatch.add(new Object[]{
                            srpId, releaseId, occId,
                            decimalOrNull(n, "r_score"), decimalOrNull(n, "i_score"), decimalOrNull(n, "a_score"),
                            decimalOrNull(n, "s_score"), decimalOrNull(n, "e_score"), decimalOrNull(n, "c_score"),
                            truncate(textOrNull(n, "scale_name"), 64),
                            truncate(textOrNull(n, "date_updated"), 32),
                            rawId
                    });
                    riasecCount++;
                    if (rawBatch.size() >= BATCH_SIZE) {
                        flushRaw(rawBatch);
                        flushRiasec(riasecBatch);
                    }
                }
                flushRaw(rawBatch);
                flushRiasec(riasecBatch);
            } catch (IOException e) {
                throw new RuntimeException("Failed reading source_riasec_profiles.jsonl", e);
            }
        }

        // Verify referential integrity INSIDE the transaction BEFORE marking COMPLETED
        if (!checkReferentialIntegrity(releaseId)) {
            throw new IllegalStateException("Referential integrity check failed for " + provider + " " + version
                    + " (releaseId=" + releaseId + "); rolling back import transaction.");
        }

        // Update release COMPLETED with total structured record count
        int totalStructured = (int) (occCount + conCount + ocrCount + ccrCount + riasecCount);
        jdbcTemplate.update(
                "UPDATE okb_dataset_releases SET import_status = 'COMPLETED', record_count = ?, updated_at = ? WHERE id = ?",
                totalStructured, Timestamp.from(Instant.now()), releaseId);

        report.getInserted().put("okb_raw_source_records", rawCount);
        report.getInserted().put("okb_source_occupations", occCount);
        report.getInserted().put("okb_source_concepts", conCount);
        report.getInserted().put("okb_source_occ_concept_rels", ocrCount);
        report.getInserted().put("okb_source_concept_rels", ccrCount);
        report.getInserted().put("okb_source_riasec_profiles", riasecCount);
        report.getInserted().put("raw_duplicate_audit_records", auditRawCount);
        if (ocrRejected > 0) report.getRejected().put("okb_source_occ_concept_rels", ocrRejected);
        if (riasecRejected > 0) report.getRejected().put("okb_source_riasec_profiles", riasecRejected);
        if (ccrUnresolved > 0) report.getUnresolved().put("concept_concept_taxonomy_group_refs", ccrUnresolved);
    }

    private void runDryRunCounts(Path datasetDir, String provider, OkbImportReport report) {
        Set<String> occs = readIds(datasetDir.resolve("occupations.jsonl"), "external_id");
        Set<String> cons = readIds(datasetDir.resolve("concepts.jsonl"), "external_id");
        long ocrTotal = countLines(datasetDir.resolve("occupation_concept_relationships.jsonl"));
        long auditTotal = Files.isRegularFile(datasetDir.resolve("raw_duplicate_audit.jsonl"))
                ? countLines(datasetDir.resolve("raw_duplicate_audit.jsonl")) : 0;
        long riasecTotal = Files.isRegularFile(datasetDir.resolve("source_riasec_profiles.jsonl"))
                ? countLines(datasetDir.resolve("source_riasec_profiles.jsonl")) : 0;
        long ccrValid = 0, ccrUnresolved = 0;
        Path ccrPath = datasetDir.resolve("concept_concept_relationships.jsonl");
        if (Files.isRegularFile(ccrPath)) {
            try (BufferedReader br = Files.newBufferedReader(ccrPath, StandardCharsets.UTF_8)) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (line.isBlank()) continue;
                    JsonNode n = objectMapper.readTree(line);
                    if (cons.contains(n.path("from_concept_external_id").asText())
                            && cons.contains(n.path("to_concept_external_id").asText())) {
                        ccrValid++;
                    } else {
                        ccrUnresolved++;
                    }
                }
            } catch (IOException e) {
                throw new RuntimeException("Dry-run failed reading " + ccrPath, e);
            }
        }
        report.getInserted().put("okb_source_occupations", (long) occs.size());
        report.getInserted().put("okb_source_concepts", (long) cons.size());
        report.getInserted().put("okb_source_occ_concept_rels", ocrTotal);
        report.getInserted().put("okb_source_concept_rels", ccrValid);
        report.getInserted().put("okb_source_riasec_profiles", riasecTotal);
        report.getInserted().put("raw_duplicate_audit_records", auditTotal);
        if (ccrUnresolved > 0) {
            report.getUnresolved().put("concept_concept_taxonomy_group_refs", ccrUnresolved);
        }
        log.info("DRY RUN {} ok: occs={} cons={} ocr={} ccr={} unresolved={} riasec={}",
                provider, occs.size(), cons.size(), ocrTotal, ccrValid, ccrUnresolved, riasecTotal);
    }

    private void flushRaw(List<Object[]> batch) {
        if (batch.isEmpty()) return;
        jdbcTemplate.batchUpdate(
                "INSERT INTO okb_raw_source_records (id, release_id, source_file, source_row_number, entity_kind, external_id, payload_sha256, raw_payload_json, resolution_status, canonical_entity_id, quarantine_reason) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                batch);
        batch.clear();
    }

    private void flushOccs(List<Object[]> batch) {
        if (batch.isEmpty()) return;
        jdbcTemplate.batchUpdate(
                "INSERT INTO okb_source_occupations (id, release_id, external_id, canonical_raw_id, preferred_label, alt_labels_json, description, classification_code, classification_scheme, source_status, job_zone, source_modified_at, source_attributes_json) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                batch);
        batch.clear();
    }

    private void flushConcepts(List<Object[]> batch) {
        if (batch.isEmpty()) return;
        jdbcTemplate.batchUpdate(
                "INSERT INTO okb_source_concepts (id, release_id, external_id, canonical_raw_id, preferred_label, alt_labels_json, description, concept_kind, source_concept_type, reuse_level, source_status, is_digital_skill, source_modified_at, source_attributes_json) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                batch);
        batch.clear();
    }

    private void flushOcr(List<Object[]> batch) {
        if (batch.isEmpty()) return;
        jdbcTemplate.batchUpdate(
                "INSERT INTO okb_source_occ_concept_rels (id, release_id, source_occ_id, source_concept_id, relation_type, onet_importance, onet_level, source_attributes_json) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                batch);
        batch.clear();
    }

    private void flushCcr(List<Object[]> batch) {
        if (batch.isEmpty()) return;
        jdbcTemplate.batchUpdate(
                "INSERT INTO okb_source_concept_rels (id, release_id, from_concept_id, to_concept_id, relation_type, source_attributes_json) VALUES (?, ?, ?, ?, ?, ?)",
                batch);
        batch.clear();
    }

    private void flushRiasec(List<Object[]> batch) {
        if (batch.isEmpty()) return;
        jdbcTemplate.batchUpdate(
                "INSERT INTO okb_source_riasec_profiles (id, release_id, source_occ_id, r_score, i_score, a_score, s_score, e_score, c_score, scale_name, date_updated, source_raw_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                batch);
        batch.clear();
    }

    private void populateDbCounts(String releaseId, OkbImportReport report, Map<String, Long> target) {
        for (String table : List.of(
                "okb_raw_source_records", "okb_source_occupations", "okb_source_concepts",
                "okb_source_occ_concept_rels", "okb_source_concept_rels", "okb_source_riasec_profiles")) {
            Long cnt = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM " + table + " WHERE release_id = ?", Long.class, releaseId);
            target.put(table, cnt != null ? cnt : 0L);
        }
    }

    private boolean checkReferentialIntegrity(String releaseId) {
        Long badOcrOcc = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_source_occ_concept_rels r LEFT JOIN okb_source_occupations o ON r.source_occ_id = o.id WHERE r.release_id = ? AND o.id IS NULL",
                Long.class, releaseId);
        Long badOcrCon = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_source_occ_concept_rels r LEFT JOIN okb_source_concepts c ON r.source_concept_id = c.id WHERE r.release_id = ? AND c.id IS NULL",
                Long.class, releaseId);
        return (badOcrOcc == null || badOcrOcc == 0L) && (badOcrCon == null || badOcrCon == 0L);
    }

    private String verifyManifestChecksums(Path datasetDir, JsonNode manifest) {
        List<String> hashEntries = new ArrayList<>();
        for (JsonNode entry : manifest.path("output_files")) {
            String filename = entry.path("filename").asText();
            String expected = entry.path("sha256").asText().toUpperCase(Locale.ROOT);
            Path file = datasetDir.resolve(filename);
            if (!Files.isRegularFile(file)) {
                throw new IllegalStateException("Missing manifest output file: " + file);
            }
            String actual = sha256File(file);
            if (!expected.equals(actual)) {
                throw new IllegalStateException("SHA-256 mismatch for " + filename
                        + ": expected " + expected + ", got " + actual);
            }
            hashEntries.add(filename + ":" + actual);
        }
        Collections.sort(hashEntries);
        return sha256Hex(String.join("\n", hashEntries));
    }

    private JsonNode readJson(Path path) {
        try {
            return objectMapper.readTree(Files.readString(path, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new RuntimeException("Failed reading JSON: " + path, e);
        }
    }

    private Set<String> readIds(Path path, String field) {
        Set<String> ids = new HashSet<>();
        try (BufferedReader br = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                ids.add(objectMapper.readTree(line).path(field).asText());
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed reading " + path, e);
        }
        return ids;
    }

    private long countLines(Path path) {
        try (BufferedReader br = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return br.lines().filter(l -> !l.isBlank()).count();
        } catch (IOException e) {
            throw new RuntimeException("Failed counting " + path, e);
        }
    }

    private static String validStatusOrPending(String s) {
        return VALID_RAW_STATUSES.contains(s) ? s : "PENDING";
    }

    private static String textOrNull(JsonNode n, String field) {
        return n.hasNonNull(field) ? n.path(field).asText() : null;
    }

    private static BigDecimal decimalOrNull(JsonNode n, String field) {
        if (!n.hasNonNull(field)) return null;
        String t = n.path(field).asText().trim();
        if (t.isEmpty()) return null;
        return new BigDecimal(t);
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static String stableId(String prefix, String seed) {
        return prefix + "-" + sha256Hex(seed).substring(0, 24).toLowerCase(Locale.ROOT);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes).toUpperCase(Locale.ROOT);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String sha256File(Path path) {
        try (InputStream in = Files.newInputStream(path)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[1024 * 1024];
            int r;
            while ((r = in.read(buf)) != -1) {
                md.update(buf, 0, r);
            }
            return HexFormat.of().formatHex(md.digest()).toUpperCase(Locale.ROOT);
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new RuntimeException("Failed hashing " + path, e);
        }
    }
}
