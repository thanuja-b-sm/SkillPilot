package com.skillpilot.service.market;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.CareerExternalMapping;
import com.skillpilot.entity.DataIngestionRun;
import com.skillpilot.entity.StagedCareerRecord;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.repository.CareerExternalMappingRepository;
import com.skillpilot.repository.DataIngestionRunRepository;
import com.skillpilot.repository.StagedCareerRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Repeatable, idempotent loader for the Phase 4 bounded ICT expansion bundle.
 *
 * - Reuses existing data_ingestion_runs and staged_career_records tables (zero schema changes).
 * - Deduplicates strictly by (source='ONET', source_external_id=onet_soc_code,
 *   ingestionRun.sourceVersion='31.1', ingestionRun.triggerType='PHASE4_BUNDLE').
 * - Preserves all historical staged records and administrator review decisions untouched.
 * - Flags any overlapping historical staged records or existing career_external_mappings
 *   in diff_summary_json.overlapNotice for explicit human review (never auto-maps or auto-approves).
 * - Keeps unapproved RIASEC profiles (raw 1-7 + normalized 0-100) and unapproved O*NET source
 *   skills (IM/LV preserved, required_level=null) inside diff_summary_json so neither careers,
 *   career_riasec_profiles, nor career_skill_requirements receive unreviewed rows.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class Phase4CandidateStagingService {

    public static final String BUNDLE_TYPE = "PHASE4_ICT_EXPANSION";
    public static final String TRIGGER_TYPE = "PHASE4_BUNDLE";
    public static final String SOURCE_RELEASE = "31.1";
    public static final String DEFAULT_BUNDLE_REL_PATH =
            "local-data/05_import_ready/phase4_expansion/ict_expansion_candidates_v1.json";

    private static final List<String> RIASEC_DIMS = List.of("R", "I", "A", "S", "E", "C");

    private final DataIngestionRunRepository runRepository;
    private final StagedCareerRecordRepository stagedRecordRepository;
    private final CareerExternalMappingRepository externalMappingRepository;
    private final ObjectMapper objectMapper;

    public record StagingSummary(
            String ingestionRunId,
            String source,
            String sourceRelease,
            String bundleSha256,
            int totalInBundle,
            int importedCount,
            int skippedExistingCount
    ) {}

    @Transactional
    public StagingSummary stageDefaultBundle(String adminEmail) {
        return stageBundlePath(resolveDefaultBundlePath(), adminEmail);
    }

    @Transactional
    public StagingSummary stageBundlePath(Path bundlePath, String adminEmail) {
        byte[] bytes = readBundleFile(bundlePath);
        return stageBundleBytes(bytes, adminEmail);
    }

    @Transactional(readOnly = true)
    public StagingSummary dryRunDefaultBundle() {
        return dryRunBundlePath(resolveDefaultBundlePath());
    }

    @Transactional(readOnly = true)
    public StagingSummary dryRunBundlePath(Path bundlePath) {
        byte[] bytes = readBundleFile(bundlePath);
        return dryRunBundleBytes(bytes);
    }

    @Transactional(readOnly = true)
    public StagingSummary dryRunBundleBytes(byte[] bundleBytes) {
        if (bundleBytes == null || bundleBytes.length == 0) {
            throw new BadRequestException("Expansion bundle content is empty.");
        }
        String sha256 = sha256Hex(bundleBytes);
        JsonNode root = parseAndValidateRoot(bundleBytes);
        JsonNode candidates = root.path("candidates");
        String sourceRelease = SOURCE_RELEASE;

        int wouldImport = 0;
        int wouldSkip = 0;
        for (JsonNode cand : candidates) {
            String socCode = cand.path("onet_soc_code").asText("").trim();
            validateCandidateNode(cand, socCode);
            if (stagedRecordRepository.existsBySourceAndSourceExternalIdAndIngestionRun_SourceVersionAndIngestionRun_TriggerType(
                    "ONET", socCode, sourceRelease, TRIGGER_TYPE)) {
                wouldSkip++;
            } else {
                wouldImport++;
            }
        }
        return new StagingSummary(null, "ONET", sourceRelease, sha256, candidates.size(), wouldImport, wouldSkip);
    }

    private byte[] readBundleFile(Path bundlePath) {
        if (!Files.exists(bundlePath)) {
            throw new BadRequestException("Phase 4 expansion bundle not found at: " + bundlePath.toAbsolutePath());
        }
        try {
            return Files.readAllBytes(bundlePath);
        } catch (Exception e) {
            throw new BadRequestException("Failed to read Phase 4 expansion bundle: " + e.getMessage());
        }
    }

    private JsonNode parseAndValidateRoot(byte[] bundleBytes) {
        JsonNode root;
        try {
            root = objectMapper.readTree(new String(bundleBytes, StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new BadRequestException("Invalid JSON in Phase 4 expansion bundle: " + e.getMessage());
        }
        String schemaVersion = root.path("schema_version").asText("");
        if (!"phase4-ict-expansion-v1.0".equals(schemaVersion)) {
            throw new BadRequestException("Unsupported expansion bundle schema_version: " + schemaVersion);
        }
        JsonNode candidates = root.path("candidates");
        if (!candidates.isArray() || candidates.isEmpty()) {
            throw new BadRequestException("Expansion bundle contains no candidates.");
        }
        return root;
    }

    private void validateCandidateNode(JsonNode cand, String socCode) {
        String slug = cand.path("canonical_career_id").asText("").trim();
        String title = cand.path("title").asText("").trim();
        if (socCode.isEmpty() || slug.isEmpty() || title.isEmpty()) {
            throw new BadRequestException("Candidate missing required identifier/title fields.");
        }
        JsonNode rawRiasec = cand.path("riasec_raw_1_7");
        JsonNode normRiasec = cand.path("riasec_normalized_0_100");
        for (String dim : RIASEC_DIMS) {
            if (!rawRiasec.has(dim) || !rawRiasec.get(dim).isNumber()
                    || !normRiasec.has(dim) || !normRiasec.get(dim).isNumber()) {
                throw new BadRequestException("Candidate [" + socCode + "] missing RIASEC dimension: " + dim);
            }
        }
    }

    @Transactional
    public StagingSummary stageBundleBytes(byte[] bundleBytes, String adminEmail) {
        if (bundleBytes == null || bundleBytes.length == 0) {
            throw new BadRequestException("Expansion bundle content is empty.");
        }

        String sha256 = sha256Hex(bundleBytes);
        JsonNode root;
        try {
            root = objectMapper.readTree(new String(bundleBytes, StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new BadRequestException("Invalid JSON in Phase 4 expansion bundle: " + e.getMessage());
        }

        String schemaVersion = root.path("schema_version").asText("");
        if (!"phase4-ict-expansion-v1.0".equals(schemaVersion)) {
            throw new BadRequestException("Unsupported expansion bundle schema_version: " + schemaVersion);
        }
        JsonNode candidates = root.path("candidates");
        if (!candidates.isArray() || candidates.isEmpty()) {
            throw new BadRequestException("Expansion bundle contains no candidates.");
        }

        String sourceRelease = SOURCE_RELEASE;
        String license = root.path("license").asText("CC BY 4.0");
        String attribution = root.path("attribution").asText("O*NET 31.1 Database, USDOL/ETA.");

        DataIngestionRun run = runRepository.saveAndFlush(DataIngestionRun.builder()
                .id("p4run-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .source("ONET")
                .sourceVersion(sourceRelease)
                .triggerType(TRIGGER_TYPE)
                .startedAt(LocalDateTime.now())
                .status("IN_PROGRESS")
                .checksum(sha256)
                .createdBy(adminEmail != null && !adminEmail.isBlank() ? adminEmail : "system")
                .build());

        int imported = 0;
        int skipped = 0;

        for (JsonNode cand : candidates) {
            String socCode = cand.path("onet_soc_code").asText("").trim();
            String slug = cand.path("canonical_career_id").asText("").trim();
            String title = cand.path("title").asText("").trim();
            String category = cand.path("category").asText("").trim();
            String description = cand.path("description").asText("").trim();

            if (socCode.isEmpty() || slug.isEmpty() || title.isEmpty()) {
                throw new BadRequestException("Candidate missing required identifier/title fields.");
            }

            // Validate complete 6/6 RIASEC raw & normalized
            JsonNode rawRiasec = cand.path("riasec_raw_1_7");
            JsonNode normRiasec = cand.path("riasec_normalized_0_100");
            for (String dim : RIASEC_DIMS) {
                if (!rawRiasec.has(dim) || !rawRiasec.get(dim).isNumber()
                        || !normRiasec.has(dim) || !normRiasec.get(dim).isNumber()) {
                    throw new BadRequestException("Candidate [" + socCode + "] missing RIASEC dimension: " + dim);
                }
            }

            // Strict source-version + trigger-type scoped idempotency:
            // (source='ONET', source_external_id=socCode, ingestionRun.sourceVersion='31.1', ingestionRun.triggerType='PHASE4_BUNDLE').
            // Leaves all historical manual O*NET 31.0 staged records and admin decisions untouched.
            if (stagedRecordRepository.existsBySourceAndSourceExternalIdAndIngestionRun_SourceVersionAndIngestionRun_TriggerType(
                    "ONET", socCode, sourceRelease, TRIGGER_TYPE)) {
                skipped++;
                continue;
            }

            Map<String, Object> diffPayload = new LinkedHashMap<>();
            diffPayload.put("bundleType", BUNDLE_TYPE);
            diffPayload.put("bundleSha256", sha256);
            diffPayload.put("sourceRelease", sourceRelease);
            diffPayload.put("sourceScaleRiasec", "ONET_1_7");
            diffPayload.put("license", license);
            diffPayload.put("attribution", attribution);
            diffPayload.put("riasecRaw1to7", objectMapper.convertValue(rawRiasec, Map.class));
            diffPayload.put("riasecNormalized0to100", objectMapper.convertValue(normRiasec, Map.class));
            diffPayload.put("sourceSkillsPendingReview", objectMapper.convertValue(cand.path("source_skills"), List.class));

            // Flag any historical non-PHASE4_BUNDLE staged records or existing external mappings
            // for explicit human review; never auto-map, auto-approve, or overwrite historical rows.
            Map<String, Object> overlapNotice = buildOverlapNotice(socCode);
            if (overlapNotice != null) {
                diffPayload.put("overlapNotice", overlapNotice);
            }

            String diffJson;
            try {
                diffJson = objectMapper.writeValueAsString(diffPayload);
            } catch (Exception e) {
                throw new BadRequestException("Failed to serialize staging metadata for " + socCode);
            }

            stagedRecordRepository.save(StagedCareerRecord.builder()
                    .id(UUID.randomUUID().toString())
                    .ingestionRun(run)
                    .source("ONET")
                    .sourceExternalId(socCode)
                    .sourceTitle(title)
                    .proposedCareerId(slug)
                    .proposedTitle(title)
                    .proposedCategory(category.isEmpty() ? "ICT" : category)
                    .proposedDescription(description.isEmpty() ? title : description)
                    .changeType("NEW")
                    .reviewStatus("PENDING_REVIEW")
                    .mappingStatus("UNMAPPED")
                    .confidence("MEDIUM")
                    .stagedSkillsJson(null) // Unreviewed O*NET source skills live strictly in diff_summary_json
                    .diffSummaryJson(diffJson)
                    .build());
            imported++;
        }

        run.setStatus("COMPLETED");
        run.setCompletedAt(LocalDateTime.now());
        run.setRecordCount(candidates.size());
        run.setNewCount(imported);
        run.setUnchangedCount(skipped);
        run.setReviewCount(imported);
        runRepository.save(run);

        log.info("Phase 4 ICT bundle staged: imported={}, skippedExisting={}, total={}", imported, skipped, candidates.size());
        return new StagingSummary(run.getId(), "ONET", sourceRelease, sha256, candidates.size(), imported, skipped);
    }

    private Map<String, Object> buildOverlapNotice(String socCode) {
        List<StagedCareerRecord> priorStaged =
                stagedRecordRepository.findBySourceAndSourceExternalIdAndIngestionRun_TriggerTypeNot(
                        "ONET", socCode, TRIGGER_TYPE);
        List<CareerExternalMapping> existingMappings =
                externalMappingRepository.findBySourceAndExternalId("ONET", socCode);

        if (priorStaged.isEmpty() && existingMappings.isEmpty()) {
            return null;
        }

        Set<String> priorVersions = new LinkedHashSet<>();
        Set<String> priorCareerIds = new LinkedHashSet<>();
        for (StagedCareerRecord rec : priorStaged) {
            if (rec.getIngestionRun() != null && rec.getIngestionRun().getSourceVersion() != null) {
                priorVersions.add(rec.getIngestionRun().getSourceVersion());
            }
            if (rec.getProposedCareerId() != null && !rec.getProposedCareerId().isBlank()) {
                priorCareerIds.add(rec.getProposedCareerId());
            }
        }

        List<Map<String, Object>> mappingSummaries = new ArrayList<>();
        for (CareerExternalMapping m : existingMappings) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("careerId", m.getCareer() != null ? m.getCareer().getId() : null);
            item.put("sourceVersion", m.getSourceVersion());
            item.put("mappingConfidence", m.getMappingConfidence());
            item.put("reviewStatus", m.getReviewStatus());
            mappingSummaries.add(item);
        }

        Map<String, Object> notice = new LinkedHashMap<>();
        notice.put("warning", true);
        notice.put("message",
                "Overlaps with existing historical staged record(s) and/or career external mapping(s) sharing ONET SOC "
                        + socCode + ". Review explicitly before approving as a standalone career; no external mappings were auto-created or approved.");
        notice.put("priorStagedCount", priorStaged.size());
        notice.put("priorSourceVersions", new ArrayList<>(priorVersions));
        notice.put("priorProposedCareerIds", new ArrayList<>(priorCareerIds));
        notice.put("existingCareerMappings", mappingSummaries);
        return notice;
    }

    Path resolveDefaultBundlePath() {
        Path direct = Path.of(DEFAULT_BUNDLE_REL_PATH);
        if (Files.exists(direct)) return direct;
        return Path.of("..").resolve(DEFAULT_BUNDLE_REL_PATH);
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes)).toUpperCase(Locale.ROOT);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
