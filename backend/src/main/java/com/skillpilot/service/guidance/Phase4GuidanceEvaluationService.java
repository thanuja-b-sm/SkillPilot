package com.skillpilot.service.guidance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserTargetCareer;
import com.skillpilot.entity.assessment.StudentInterestProfile;
import com.skillpilot.entity.guidance.*;
import com.skillpilot.entity.okb.CareerRiasecProfile;
import com.skillpilot.entity.okb.OkbCareerPublication;
import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.CareerEducationProfileRepository;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.repository.UserTargetCareerRepository;
import com.skillpilot.repository.assessment.StudentInterestProfileRepository;
import com.skillpilot.repository.guidance.CareerWorkValueProfileRepository;
import com.skillpilot.repository.guidance.Phase4GuidanceEvaluationRepository;
import com.skillpilot.repository.guidance.Phase4ScoringConfigurationRepository;
import com.skillpilot.repository.okb.CareerRiasecProfileRepository;
import com.skillpilot.repository.okb.OkbCareerPublicationRepository;
import com.skillpilot.service.assessment.Phase3StudentProfileQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Orchestrates independent Career Suitability & Readiness evaluations.
 *
 * - Reads Phase 3 data EXCLUSIVELY via Phase3StudentProfileQueryService (read-only).
 * - NEVER writes to Phase 3, V5, or legacy user_skills tables.
 * - Acquires PESSIMISTIC_WRITE lock on users row for concurrency-safe atomic replacement.
 * - Persists full immutable input_snapshot_json + SHA-256 checksum for exact historical replay.
 */
@Service
@RequiredArgsConstructor
public class Phase4GuidanceEvaluationService {

    private final UserRepository userRepo;
    private final UserTargetCareerRepository userTargetCareerRepo;
    private final CareerRepository careerRepo;
    private final CareerEducationProfileRepository educationProfileRepo;
    private final CareerRiasecProfileRepository careerRiasecRepo;
    private final OkbCareerPublicationRepository okbPublicationRepo;
    private final CareerWorkValueProfileRepository workValueRepo;
    private final StudentInterestProfileRepository interestProfileRepo;
    private final Phase4ScoringConfigurationRepository configRepo;
    private final Phase4GuidanceEvaluationRepository evaluationRepo;

    private final Phase3StudentProfileQueryService phase3QueryService;
    private final CareerSuitabilityEngine suitabilityEngine;
    private final CareerReadinessEngine readinessEngine;
    private final CanonicalSnapshotSerializer snapshotSerializer;
    private final ObjectMapper objectMapper;

    public record EvaluationDetail(
            CareerSuitabilityEngine.SuitabilityResult suitability,
            CareerReadinessEngine.ReadinessResult readiness
    ) {}

    public record EvaluationView(
            Phase4GuidanceEvaluation entity,
            String careerTitle,
            String careerCategory,
            EvaluationDetail detail,
            boolean snapshotChecksumValid
    ) {}

    @Transactional
    public List<EvaluationView> evaluateAllActiveCareers(String userId) {
        // 1. Serialize concurrent evaluations per student
        User lockedUser = userRepo.findByIdWithLock(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        Phase4ScoringConfiguration config = getActiveConfig();
        Phase3StudentProfileQueryService.Phase3StudentEvidenceSnapshot studentSnap =
                phase3QueryService.getEvidenceSnapshot(userId);

        StudentInterestProfile interestRef = (studentSnap.latestInterestProfile() != null)
                ? interestProfileRepo.findById(studentSnap.latestInterestProfile().profileId()).orElse(null)
                : null;

        List<Career> activeCareers = careerRepo.findByIsActiveTrue().stream()
                .sorted(Comparator.comparing(Career::getTitle, String.CASE_INSENSITIVE_ORDER))
                .toList();
        List<EvaluationView> results = new ArrayList<>();

        CareerSuitabilityEngine.SuitabilityConfig suitCfg = new CareerSuitabilityEngine.SuitabilityConfig(
                config.getRiasecWeight(),
                config.getWorkValuesWeight(),
                config.getAcademicWeight(),
                config.getRiasecWeightFloor(),
                config.getElevationWarningSpreadThreshold(),
                config.getAcademicAliasVersion()
        );

        for (Career career : activeCareers) {
            // Load career skill requirements
            List<CareerReadinessEngine.SkillRequirementInput> skillReqs = career.getRequiredSkills().stream()
                    .filter(r -> r != null && r.getSkill() != null)
                    .sorted(Comparator.comparing(r -> r.getSkill().getId()))
                    .map(r -> new CareerReadinessEngine.SkillRequirementInput(
                            r.getSkill().getId(),
                            r.getSkill().getName() != null ? r.getSkill().getName() : r.getSkill().getId(),
                            r.getRequiredLevel() != null ? r.getRequiredLevel() : 1,
                            Boolean.TRUE.equals(r.getIsEssential())))
                    .toList();

            // Load career education profiles
            List<CareerSuitabilityEngine.CareerEducationInput> eduInputs =
                    educationProfileRepo.findByCareerId(career.getId()).stream()
                            .sorted(Comparator.comparing(e -> e.getFieldOfStudy() != null ? e.getFieldOfStudy() : ""))
                            .map(e -> new CareerSuitabilityEngine.CareerEducationInput(
                                    e.getFieldOfStudy(),
                                    e.getRelevanceTier(),
                                    e.getRelevanceScore() != null ? e.getRelevanceScore() : 0.0))
                            .toList();

            // Load ONLY approved active career RIASEC profile (never pending-review)
            CareerRiasecProfile approvedRiasec = careerRiasecRepo
                    .findByCareerIdAndIsCurrentTrueAndReviewStatus(career.getId(), OkbEnums.ReviewStatus.APPROVED)
                    .orElse(null);

            CareerSuitabilityEngine.CareerRiasecInput riasecInput = null;
            if (approvedRiasec != null) {
                Map<String, BigDecimal> rawMap = new LinkedHashMap<>();
                rawMap.put("R", approvedRiasec.getRScore());
                rawMap.put("I", approvedRiasec.getIScore());
                rawMap.put("A", approvedRiasec.getAScore());
                rawMap.put("S", approvedRiasec.getSScore());
                rawMap.put("E", approvedRiasec.getEScore());
                rawMap.put("C", approvedRiasec.getCScore());
                riasecInput = new CareerSuitabilityEngine.CareerRiasecInput(
                        approvedRiasec.getId(), "NORMALIZED_0_100", rawMap);
            }

            OkbCareerPublication currentPub = okbPublicationRepo
                    .findByCareerIdAndPublicationStatusAndIsCurrentPublishedTrue(career.getId(), OkbEnums.PublicationStatus.PUBLISHED)
                    .orElse(null);

            // Load ONLY approved career work-value profiles (empty by default at V44)
            Map<String, BigDecimal> approvedWorkValues = new LinkedHashMap<>();
            List<CareerWorkValueProfile> wvRows = workValueRepo.findByCareerIdAndReviewStatusOrderByValueCodeAsc(
                    career.getId(), GuidanceEnums.WorkValueReviewStatus.APPROVED);
            for (CareerWorkValueProfile row : wvRows) {
                approvedWorkValues.put(row.getValueCode(), row.getTargetScore());
            }

            // 2. Run BOTH engines independently
            Map<String, BigDecimal> stuRiasec = studentSnap.latestInterestProfile() != null
                    ? studentSnap.latestInterestProfile().riasecScores() : Map.of();
            Map<String, BigDecimal> stuWorkValues = studentSnap.latestInterestProfile() != null
                    ? studentSnap.latestInterestProfile().workValues() : Map.of();
            String stuMajor = studentSnap.academicProfile() != null
                    ? studentSnap.academicProfile().majorFieldOfStudy() : null;

            var suitRes = suitabilityEngine.evaluate(
                    suitCfg, stuRiasec, stuWorkValues, stuMajor,
                    riasecInput, approvedWorkValues, eduInputs);

            var readRes = readinessEngine.evaluate(
                    config.getEssentialSkillMultiplier(), skillReqs, studentSnap.activeSkillEvidence());

            // 3. Build immutable canonical input snapshot + checksums (no credentials/PII)
            Map<String, Object> reqFingerprintObj = new LinkedHashMap<>();
            reqFingerprintObj.put("skillRequirements", skillReqs);
            reqFingerprintObj.put("educationProfiles", eduInputs);
            var reqSnap = snapshotSerializer.serialize(reqFingerprintObj);

            Map<String, Object> inputSnapshotObj = buildInputSnapshotPayload(
                    config, career.getId(), skillReqs, eduInputs, riasecInput, approvedWorkValues, studentSnap);
            var inputSnap = snapshotSerializer.serialize(inputSnapshotObj);

            EvaluationDetail detail = new EvaluationDetail(suitRes, readRes);
            var detailSnap = snapshotSerializer.serialize(detail);

            // 4. Atomic replacement: mark prior current row false and FLUSH before inserting new row
            evaluationRepo.findFirstByUserIdAndCareerIdAndIsCurrentTrue(userId, career.getId())
                    .ifPresent(prev -> {
                        prev.setIsCurrent(false);
                        evaluationRepo.saveAndFlush(prev);
                    });

            Phase4GuidanceEvaluation entity = evaluationRepo.saveAndFlush(Phase4GuidanceEvaluation.builder()
                    .id("p4ev-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20))
                    .user(lockedUser)
                    .career(career)
                    .configVersion(config.getConfigVersion())
                    .suitabilityVersion(config.getSuitabilityVersion())
                    .readinessVersion(config.getReadinessVersion())
                    .academicAliasVersion(config.getAcademicAliasVersion())
                    .interestProfile(interestRef)
                    .careerRiasecProfile(approvedRiasec)
                    .careerRiasecSourceScale(riasecInput != null ? riasecInput.sourceScale() : null)
                    .okbPublication(currentPub)
                    .careerWorkValuesVersion(approvedWorkValues.isEmpty() ? null : "cwvp-approved-v1")
                    .careerRequirementsSnapshotSha256(reqSnap.sha256Hex())
                    .inputSnapshotJson(inputSnap.canonicalJson())
                    .inputSnapshotSha256(inputSnap.sha256Hex())
                    .suitabilityScore(suitRes.score())
                    .suitabilityCoveragePct(suitRes.coveragePct())
                    .suitabilityConfidence(suitRes.confidence())
                    .readinessScore(readRes.readinessScore())
                    .conservativeFulfillmentScore(readRes.conservativeFulfillmentScore())
                    .readinessBand(readRes.band())
                    .skillCoveragePct(readRes.skillCoveragePct())
                    .verificationRatePct(readRes.verificationSummary().verificationRatePct())
                    .anyVerifiedRatePct(readRes.verificationSummary().anyVerifiedRatePct())
                    .detailJson(detailSnap.canonicalJson())
                    .isCurrent(true)
                    .build());

            results.add(new EvaluationView(entity, career.getTitle(), career.getCategory(), detail, true));
        }

        return results;
    }

    @Transactional(readOnly = true)
    public List<EvaluationView> listCurrent(String userId) {
        return evaluationRepo.findByUserIdAndIsCurrentTrueOrderByCreatedAtDesc(userId).stream()
                .map(this::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public EvaluationView getCurrentForCareer(String userId, String careerId) {
        Phase4GuidanceEvaluation ev = evaluationRepo.findFirstByUserIdAndCareerIdAndIsCurrentTrue(userId, careerId)
                .orElseThrow(() -> new ResourceNotFoundException("No guidance evaluation found for career: " + careerId));
        return toView(ev);
    }

    @Transactional(readOnly = true)
    public List<EvaluationView> getHistoryForCareer(String userId, String careerId) {
        return evaluationRepo.findByUserIdAndCareerIdOrderByCreatedAtDesc(userId, careerId).stream()
                .map(this::toView)
                .toList();
    }

    /**
     * Strictly read-only authoritative Gap Analysis for the student's single target career.
     * Reuses the exact persisted Phase 4 evaluation output; NEVER recalculates readiness.
     */
    @Transactional(readOnly = true)
    public com.skillpilot.dto.guidance.Phase4Dtos.TargetGapAnalysisDto getTargetGapSnapshot(String userId) {
        UserTargetCareer target = userTargetCareerRepo.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("TargetCareer", "userId", userId));
        Career career = target.getCareer();

        Optional<Phase4GuidanceEvaluation> evalOpt =
                evaluationRepo.findFirstByUserIdAndCareerIdAndIsCurrentTrue(userId, career.getId());

        if (evalOpt.isEmpty()) {
            return new com.skillpilot.dto.guidance.Phase4Dtos.TargetGapAnalysisDto(
                    career.getId(),
                    career.getTitle(),
                    career.getCategory(),
                    target.getSelectionSource(),
                    target.getSourceEvaluationId(),
                    target.getSelectedAt(),
                    false,
                    true,
                    "NO_EVALUATION_YET",
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    0,
                    0,
                    0,
                    0,
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    false,
                    null
            );
        }

        EvaluationView view = toView(evalOpt.get());
        Phase4GuidanceEvaluation ev = view.entity();
        CareerReadinessEngine.ReadinessResult r = view.detail().readiness();

        // Deterministic read-only stale detection using the exact same canonical snapshot hash
        boolean isStale = false;
        String staleReason = null;
        try {
            Phase4ScoringConfiguration activeConfig = getActiveConfig();
            Phase3StudentProfileQueryService.Phase3StudentEvidenceSnapshot studentSnap =
                    phase3QueryService.getEvidenceSnapshot(userId);
            List<CareerReadinessEngine.SkillRequirementInput> skillReqs = career.getRequiredSkills().stream()
                    .filter(req -> req != null && req.getSkill() != null)
                    .sorted(Comparator.comparing(req -> req.getSkill().getId()))
                    .map(req -> new CareerReadinessEngine.SkillRequirementInput(
                            req.getSkill().getId(),
                            req.getSkill().getName() != null ? req.getSkill().getName() : req.getSkill().getId(),
                            req.getRequiredLevel() != null ? req.getRequiredLevel() : 1,
                            Boolean.TRUE.equals(req.getIsEssential())))
                    .toList();
            List<CareerSuitabilityEngine.CareerEducationInput> eduInputs =
                    educationProfileRepo.findByCareerId(career.getId()).stream()
                            .sorted(Comparator.comparing(e -> e.getFieldOfStudy() != null ? e.getFieldOfStudy() : ""))
                            .map(e -> new CareerSuitabilityEngine.CareerEducationInput(
                                    e.getFieldOfStudy(),
                                    e.getRelevanceTier(),
                                    e.getRelevanceScore() != null ? e.getRelevanceScore() : 0.0))
                            .toList();
            CareerRiasecProfile approvedRiasec = careerRiasecRepo
                    .findByCareerIdAndIsCurrentTrueAndReviewStatus(career.getId(), OkbEnums.ReviewStatus.APPROVED)
                    .orElse(null);
            CareerSuitabilityEngine.CareerRiasecInput riasecInput = null;
            if (approvedRiasec != null) {
                Map<String, BigDecimal> rawMap = new LinkedHashMap<>();
                rawMap.put("R", approvedRiasec.getRScore());
                rawMap.put("I", approvedRiasec.getIScore());
                rawMap.put("A", approvedRiasec.getAScore());
                rawMap.put("S", approvedRiasec.getSScore());
                rawMap.put("E", approvedRiasec.getEScore());
                rawMap.put("C", approvedRiasec.getCScore());
                riasecInput = new CareerSuitabilityEngine.CareerRiasecInput(
                        approvedRiasec.getId(), "NORMALIZED_0_100", rawMap);
            }
            Map<String, BigDecimal> approvedWorkValues = new LinkedHashMap<>();
            for (CareerWorkValueProfile row : workValueRepo.findByCareerIdAndReviewStatusOrderByValueCodeAsc(
                    career.getId(), GuidanceEnums.WorkValueReviewStatus.APPROVED)) {
                approvedWorkValues.put(row.getValueCode(), row.getTargetScore());
            }
            var currentHashSnap = snapshotSerializer.serialize(buildInputSnapshotPayload(
                    activeConfig, career.getId(), skillReqs, eduInputs, riasecInput, approvedWorkValues, studentSnap));
            if (!Objects.equals(currentHashSnap.sha256Hex(), ev.getInputSnapshotSha256())) {
                isStale = true;
                staleReason = "INPUTS_CHANGED_SINCE_EVALUATION";
            }
        } catch (Exception ex) {
            isStale = true;
            staleReason = "STALE_CHECK_FAILED";
        }

        List<CareerReadinessEngine.SkillGapItem> allGaps = r.gaps() != null ? r.gaps() : List.of();
        List<CareerReadinessEngine.SkillGapItem> unassessed = allGaps.stream()
                .filter(g -> g.status() == GuidanceEnums.SkillGapStatus.UNASSESSED)
                .toList();
        List<CareerReadinessEngine.SkillGapItem> essentialGaps = allGaps.stream()
                .filter(g -> g.status() != GuidanceEnums.SkillGapStatus.UNASSESSED && g.isEssential())
                .toList();
        List<CareerReadinessEngine.SkillGapItem> supportingGaps = allGaps.stream()
                .filter(g -> g.status() != GuidanceEnums.SkillGapStatus.UNASSESSED && !g.isEssential())
                .toList();

        return new com.skillpilot.dto.guidance.Phase4Dtos.TargetGapAnalysisDto(
                career.getId(),
                career.getTitle(),
                career.getCategory(),
                target.getSelectionSource(),
                target.getSourceEvaluationId(),
                target.getSelectedAt(),
                true,
                isStale,
                staleReason,
                ev.getId(),
                ev.getCreatedAt(),
                ev.getConfigVersion(),
                ev.getReadinessVersion(),
                r.readinessScore(),
                r.conservativeFulfillmentScore(),
                r.band(),
                r.skillCoveragePct(),
                r.verificationSummary(),
                r.totalRequiredSkillsCount(),
                r.essentialTotalCount(),
                r.essentialMetCount(),
                r.metSkillsCount(),
                essentialGaps,
                supportingGaps,
                unassessed,
                r.metSkills() != null ? r.metSkills() : List.of(),
                view.snapshotChecksumValid(),
                ev.getInputSnapshotSha256()
        );
    }

    private Map<String, Object> buildInputSnapshotPayload(
            Phase4ScoringConfiguration config,
            String careerId,
            List<CareerReadinessEngine.SkillRequirementInput> skillReqs,
            List<CareerSuitabilityEngine.CareerEducationInput> eduInputs,
            CareerSuitabilityEngine.CareerRiasecInput riasecInput,
            Map<String, BigDecimal> approvedWorkValues,
            Phase3StudentProfileQueryService.Phase3StudentEvidenceSnapshot studentSnap
    ) {
        Map<String, Object> inputSnapshotObj = new LinkedHashMap<>();
        inputSnapshotObj.put("configVersion", config.getConfigVersion());
        inputSnapshotObj.put("suitabilityVersion", config.getSuitabilityVersion());
        inputSnapshotObj.put("readinessVersion", config.getReadinessVersion());
        inputSnapshotObj.put("academicAliasVersion", config.getAcademicAliasVersion());
        inputSnapshotObj.put("riasecWeight", config.getRiasecWeight());
        inputSnapshotObj.put("workValuesWeight", config.getWorkValuesWeight());
        inputSnapshotObj.put("academicWeight", config.getAcademicWeight());
        inputSnapshotObj.put("riasecWeightFloor", config.getRiasecWeightFloor());
        inputSnapshotObj.put("elevationWarningSpreadThreshold", config.getElevationWarningSpreadThreshold());
        inputSnapshotObj.put("essentialSkillMultiplier", config.getEssentialSkillMultiplier());
        inputSnapshotObj.put("careerId", careerId);
        inputSnapshotObj.put("careerSkillRequirements", skillReqs);
        inputSnapshotObj.put("careerEducationProfiles", eduInputs);
        inputSnapshotObj.put("careerRiasecProfile", riasecInput);
        inputSnapshotObj.put("careerWorkValues", approvedWorkValues);
        inputSnapshotObj.put("studentAcademicProfile", studentSnap.academicProfile());
        inputSnapshotObj.put("studentInterestProfile", studentSnap.latestInterestProfile());
        inputSnapshotObj.put("studentActiveSkillEvidence", studentSnap.activeSkillEvidence());
        return inputSnapshotObj;
    }

    @Transactional(readOnly = true)
    public Phase4ScoringConfiguration getActiveConfig() {
        return configRepo.findFirstByIsActiveTrue()
                .orElseThrow(() -> new IllegalStateException("No active Phase 4 scoring configuration found."));
    }

    @Transactional(readOnly = true)
    public List<Phase4ScoringConfiguration> listConfigs() {
        return configRepo.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public com.skillpilot.dto.guidance.Phase4Dtos.GuidanceRuntimeSummaryDto getRuntimeSummary(
            com.skillpilot.config.RoadmapProperties roadmapProperties) {
        Phase4ScoringConfiguration active = configRepo.findFirstByIsActiveTrue().orElse(null);
        long activeCareers = careerRepo.countByIsActiveTrue();
        long approvedRiasec = careerRepo.findByIsActiveTrue().stream()
                .filter(c -> careerRiasecRepo
                        .findByCareerIdAndIsCurrentTrueAndReviewStatus(c.getId(), OkbEnums.ReviewStatus.APPROVED)
                        .isPresent())
                .count();
        List<CareerWorkValueProfile> allWorkValues = workValueRepo.findAll();
        long approvedWorkValueRows = allWorkValues.stream()
                .filter(w -> w.getReviewStatus() == GuidanceEnums.WorkValueReviewStatus.APPROVED)
                .count();
        BigDecimal bufferRatio = roadmapProperties != null && roadmapProperties.getCapacityBufferRatio() != null
                ? roadmapProperties.getCapacityBufferRatio()
                : com.skillpilot.config.RoadmapProperties.DEFAULT_CAPACITY_BUFFER_RATIO;

        return new com.skillpilot.dto.guidance.Phase4Dtos.GuidanceRuntimeSummaryDto(
                active != null ? active.getConfigVersion() : null,
                active != null ? active.getSuitabilityVersion() : CareerSuitabilityEngine.METHOD_VERSION,
                active != null ? active.getReadinessVersion() : CareerReadinessEngine.METHOD_VERSION,
                active != null ? active.getAcademicAliasVersion() : AcademicAliasDictionary.VERSION,
                activeCareers,
                approvedRiasec,
                approvedWorkValueRows,
                allWorkValues.size(),
                bufferRatio,
                com.skillpilot.config.RoadmapProperties.MIN_CAPACITY_BUFFER_RATIO,
                com.skillpilot.config.RoadmapProperties.MAX_CAPACITY_BUFFER_RATIO
        );
    }

    @Transactional
    public Phase4ScoringConfiguration publishNewConfig(
            String configVersion,
            BigDecimal riasecWeight,
            BigDecimal workValuesWeight,
            BigDecimal academicWeight,
            BigDecimal riasecWeightFloor,
            BigDecimal elevationWarningSpreadThreshold,
            BigDecimal essentialSkillMultiplier,
            String rationale,
            String adminActorId
    ) {
        if (configVersion == null || configVersion.isBlank()) {
            throw new IllegalArgumentException("configVersion is required.");
        }
        if (rationale == null || rationale.isBlank()) {
            throw new IllegalArgumentException("rationale is required.");
        }
        validateRange("riasecWeight", riasecWeight, BigDecimal.ZERO, BigDecimal.ONE);
        validateRange("workValuesWeight", workValuesWeight, BigDecimal.ZERO, BigDecimal.ONE);
        validateRange("academicWeight", academicWeight, BigDecimal.ZERO, BigDecimal.ONE);
        validateRange("riasecWeightFloor", riasecWeightFloor, BigDecimal.ZERO, new BigDecimal("100.00"));
        validateRange("elevationWarningSpreadThreshold", elevationWarningSpreadThreshold, BigDecimal.ZERO, new BigDecimal("100.00"));
        validateRange("essentialSkillMultiplier", essentialSkillMultiplier, new BigDecimal("1.00"), new BigDecimal("5.00"));

        BigDecimal sum = riasecWeight.add(workValuesWeight).add(academicWeight);
        if (sum.subtract(new BigDecimal("1.000")).abs().compareTo(new BigDecimal("0.0001")) > 0) {
            throw new IllegalArgumentException("Suitability weights must sum strictly to 1.000 (got " + sum + ")");
        }
        String normalizedVersion = configVersion.trim();
        if (configRepo.findByConfigVersion(normalizedVersion).isPresent()) {
            throw new IllegalStateException("Configuration version already exists: " + normalizedVersion);
        }

        configRepo.findFirstByIsActiveTrue().ifPresent(prev -> {
            prev.setIsActive(false);
            prev.setStatus(GuidanceEnums.ConfigStatus.SUPERSEDED);
            configRepo.saveAndFlush(prev);
        });

        return configRepo.saveAndFlush(Phase4ScoringConfiguration.builder()
                .id("p4cfg-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .configVersion(normalizedVersion)
                .suitabilityVersion(CareerSuitabilityEngine.METHOD_VERSION)
                .readinessVersion(CareerReadinessEngine.METHOD_VERSION)
                .academicAliasVersion(AcademicAliasDictionary.VERSION)
                .riasecWeight(riasecWeight)
                .workValuesWeight(workValuesWeight)
                .academicWeight(academicWeight)
                .riasecWeightFloor(riasecWeightFloor)
                .elevationWarningSpreadThreshold(elevationWarningSpreadThreshold)
                .essentialSkillMultiplier(essentialSkillMultiplier)
                .status(GuidanceEnums.ConfigStatus.ACTIVE)
                .isActive(true)
                .publishedBy(adminActorId)
                .publishedAt(LocalDateTime.now())
                .rationale(rationale.trim())
                .build());
    }

    private static void validateRange(String name, BigDecimal value, BigDecimal min, BigDecimal max) {
        if (value == null) {
            throw new IllegalArgumentException(name + " is required.");
        }
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max + " (got " + value + ").");
        }
    }

    @Transactional
    public List<CareerWorkValueProfile> upsertWorkValues(
            String careerId,
            Map<String, BigDecimal> values,
            GuidanceEnums.WorkValueReviewStatus status,
            String sourceNote
    ) {
        Career career = careerRepo.findById(careerId)
                .orElseThrow(() -> new ResourceNotFoundException("Career not found: " + careerId));
        for (Map.Entry<String, BigDecimal> entry : values.entrySet()) {
            if (!CareerSuitabilityEngine.WORK_VALUE_ORDER.contains(entry.getKey())) {
                throw new IllegalArgumentException("Unsupported work value code: " + entry.getKey());
            }
            if (entry.getValue() == null || entry.getValue().doubleValue() < 0.0 || entry.getValue().doubleValue() > 100.0) {
                throw new IllegalArgumentException("targetScore must be between 0 and 100 for " + entry.getKey());
            }
        }
        List<CareerWorkValueProfile> existing = workValueRepo.findByCareerIdOrderByValueCodeAsc(careerId);
        Map<String, CareerWorkValueProfile> byCode = new HashMap<>();
        existing.forEach(e -> byCode.put(e.getValueCode(), e));

        for (Map.Entry<String, BigDecimal> entry : values.entrySet()) {
            CareerWorkValueProfile row = byCode.getOrDefault(entry.getKey(),
                    CareerWorkValueProfile.builder()
                            .id("cwvp-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                            .career(career)
                            .valueCode(entry.getKey())
                            .build());
            row.setTargetScore(entry.getValue());
            row.setReviewStatus(status != null ? status : GuidanceEnums.WorkValueReviewStatus.PENDING_REVIEW);
            row.setSourceNote(sourceNote);
            workValueRepo.save(row);
        }
        return workValueRepo.findByCareerIdOrderByValueCodeAsc(careerId);
    }

    private EvaluationView toView(Phase4GuidanceEvaluation ev) {
        try {
            EvaluationDetail detail = objectMapper.readValue(ev.getDetailJson(), EvaluationDetail.class);
            boolean checksumOk = snapshotSerializer.verifyChecksum(ev.getInputSnapshotJson(), ev.getInputSnapshotSha256());
            return new EvaluationView(ev, ev.getCareer().getTitle(), ev.getCareer().getCategory(), detail, checksumOk);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to deserialize evaluation detail for " + ev.getId(), e);
        }
    }
}
