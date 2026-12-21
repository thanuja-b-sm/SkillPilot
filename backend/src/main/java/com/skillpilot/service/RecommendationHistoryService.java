package com.skillpilot.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.skillpilot.dto.response.*;
import com.skillpilot.entity.*;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.*;
import com.skillpilot.service.matching.CareerMatchingEngineV5;
import com.skillpilot.service.matching.CareerMatchingProfile;
import com.skillpilot.service.matching.UserCareerEvidence;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationHistoryService {

    public static final String STATUS_CURRENT = "CURRENT";
    public static final String STATUS_SUPERSEDED = "SUPERSEDED";
    public static final String STATUS_FAILED = "FAILED";

    public static final String TRIGGER_DISCOVERY_COMPLETED = "DISCOVERY_COMPLETED";
    public static final String TRIGGER_EVIDENCE_UPDATED = "EVIDENCE_UPDATED";
    public static final String TRIGGER_MANUAL_RECALCULATION = "MANUAL_RECALCULATION";
    public static final String TRIGGER_INITIAL_EVALUATION = "INITIAL_EVALUATION";

    public static final String CHANGE_INITIAL_RUN = "INITIAL_RUN";
    public static final String CHANGE_USER_EVIDENCE = "USER_EVIDENCE_CHANGED";
    public static final String CHANGE_CAREER_DATA = "CAREER_DATA_CHANGED";
    public static final String CHANGE_ALGORITHM = "ALGORITHM_CHANGED";
    public static final String CHANGE_CONFIG = "CONFIGURATION_CHANGED";
    public static final String CHANGE_MANUAL = "MANUAL_RECALCULATION";
    public static final String CHANGE_NO_CHANGE = "NO_CHANGE";

    public static final String DIM_SKILLS = "SKILLS";
    public static final String DIM_INTERESTS = "INTERESTS";
    public static final String DIM_ORIENTATION = "WORK_ORIENTATION";
    public static final String DIM_EDUCATION = "EDUCATION";
    public static final String DIM_EXPERIENCE = "EXPERIENCE";
    public static final String DIM_CAREER_INTENT = "CAREER_INTENT";

    private final RecommendationRunRepository recommendationRunRepository;
    private final RecommendationResultRepository recommendationResultRepository;
    private final CareerDatasetVersionRepository careerDatasetVersionRepository;
    private final AlgorithmVersionRepository algorithmVersionRepository;
    private final CareerMatchResultRepository careerMatchResultRepository;
    private final CareerMapper careerMapper;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private MatchingConfigGovernanceService matchingConfigGovernanceService;

    public void setMatchingConfigGovernanceService(MatchingConfigGovernanceService service) {
        this.matchingConfigGovernanceService = service;
    }

    /**
     * Compute a deterministic SHA-256 input fingerprint representing the exact inputs to matching.
     * Identical inputs always produce the identical 64-character hex string.
     */
    public String computeInputFingerprint(
            UserCareerEvidence evidence,
            String algorithmVersion,
            String datasetVersion,
            Map<String, Object> config
    ) {
        try {
            Map<String, Object> canonicalTree = new TreeMap<>();
            canonicalTree.put("algorithmVersion", algorithmVersion != null ? algorithmVersion : "");
            canonicalTree.put("datasetVersion", datasetVersion != null ? datasetVersion : "");
            canonicalTree.put("config", config != null ? new TreeMap<>(config) : Collections.emptyMap());

            Map<String, Object> normalizedEvidence = new TreeMap<>();
            if (evidence != null) {
                // 1. Normalized Skill map (sorted by skill ID)
                Map<String, Integer> sortedSkills = new TreeMap<>();
                if (evidence.getUserSkillMap() != null) {
                    evidence.getUserSkillMap().forEach((k, v) -> sortedSkills.put(k, v != null ? v : 0));
                }
                normalizedEvidence.put("skills", sortedSkills);

                // 2. Interest domains (sorted)
                List<String> sortedDomains = new ArrayList<>();
                if (evidence.getInterestDomains() != null) {
                    sortedDomains.addAll(evidence.getInterestDomains());
                    Collections.sort(sortedDomains);
                }
                normalizedEvidence.put("interestDomains", sortedDomains);

                // 3. Career preferences (sorted by career ID)
                Map<String, String> sortedPrefs = new TreeMap<>();
                if (evidence.getCareerPreferences() != null) {
                    evidence.getCareerPreferences().forEach((k, v) -> sortedPrefs.put(k, v != null ? v.name() : ""));
                }
                normalizedEvidence.put("careerPreferences", sortedPrefs);

                // 4. Orientation scores (sorted by dimension, rounded to 2 decimal places)
                Map<String, Double> sortedOrientation = new TreeMap<>();
                if (evidence.getOrientationScores() != null) {
                    evidence.getOrientationScores().forEach((k, v) ->
                            sortedOrientation.put(k, v != null ? Math.round(v * 100.0) / 100.0 : 0.0));
                }
                normalizedEvidence.put("orientationScores", sortedOrientation);

                // 5. User profile evidence (sanitized, lowercase, trimmed)
                User user = evidence.getUser();
                if (user != null) {
                    Map<String, Object> profileEvidence = new TreeMap<>();
                    profileEvidence.put("degreeLevel", normalizeString(user.getDegreeLevel()));
                    profileEvidence.put("majorFieldOfStudy", normalizeString(user.getMajorFieldOfStudy()));
                    profileEvidence.put("experienceYears", user.getExperienceYears() != null ? user.getExperienceYears() : 0);
                    profileEvidence.put("currentJobTitle", normalizeString(user.getCurrentJobTitle()));
                    profileEvidence.put("careerGoal", normalizeString(user.getCareerGoal()));
                    normalizedEvidence.put("profile", profileEvidence);
                }
            }
            canonicalTree.put("evidence", normalizedEvidence);

            ObjectMapper canonicalMapper = objectMapper.copy()
                    .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
            String jsonCanonical = canonicalMapper.writeValueAsString(canonicalTree);

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(jsonCanonical.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            log.error("Failed to compute deterministic input fingerprint: {}", e.getMessage(), e);
            throw new IllegalStateException("Failed to compute recommendation input fingerprint", e);
        }
    }

    /**
     * Captures an immutable snapshot of user career evidence consumed by v5.
     * STRICTLY EXCLUDES passwords, hashes, tokens, emails, OTPs.
     */
    public String captureUserEvidenceSnapshot(UserCareerEvidence evidence) {
        try {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            User user = evidence.getUser();

            if (user != null) {
                snapshot.put("userId", user.getId());
                snapshot.put("degreeLevel", user.getDegreeLevel());
                snapshot.put("majorFieldOfStudy", user.getMajorFieldOfStudy());
                snapshot.put("educationStatus", user.getEducationStatus());
                snapshot.put("experienceYears", user.getExperienceYears());
                snapshot.put("currentJobTitle", user.getCurrentJobTitle());
                snapshot.put("currentIndustry", user.getCurrentIndustry());
                snapshot.put("careerGoal", user.getCareerGoal());
                snapshot.put("preferredWorkMode", user.getPreferredWorkMode());
                snapshot.put("preferredEmploymentType", user.getPreferredEmploymentType());
            }

            // Skills
            List<Map<String, Object>> skillsList = new ArrayList<>();
            if (evidence.getUserSkillMap() != null) {
                new TreeMap<>(evidence.getUserSkillMap()).forEach((k, v) -> {
                    Map<String, Object> sm = new LinkedHashMap<>();
                    sm.put("skillId", k);
                    sm.put("assessedLevel", v);
                    skillsList.add(sm);
                });
            }
            snapshot.put("skills", skillsList);

            // Interest Domains
            List<String> domains = new ArrayList<>(evidence.getInterestDomains() != null ? evidence.getInterestDomains() : Collections.emptySet());
            Collections.sort(domains);
            snapshot.put("interestDomains", domains);

            // Career Preferences
            List<Map<String, Object>> prefsList = new ArrayList<>();
            if (evidence.getCareerPreferences() != null) {
                new TreeMap<>(evidence.getCareerPreferences()).forEach((k, v) -> {
                    Map<String, Object> pm = new LinkedHashMap<>();
                    pm.put("careerId", k);
                    pm.put("preference", v != null ? v.name() : null);
                    prefsList.add(pm);
                });
            }
            snapshot.put("careerPreferences", prefsList);

            // Work Orientation Scores
            Map<String, Double> orientation = new TreeMap<>();
            if (evidence.getOrientationScores() != null) {
                evidence.getOrientationScores().forEach((k, v) ->
                        orientation.put(k, v != null ? Math.round(v * 100.0) / 100.0 : 0.0));
            }
            snapshot.put("workOrientation", orientation);

            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception e) {
            log.error("Failed to capture user evidence snapshot: {}", e.getMessage(), e);
            return "{}";
        }
    }

    /**
     * Captures career requirements snapshot consumed by the v5 engine.
     */
    public String captureCareerRequirementsSnapshot(List<CareerMatchingProfile> profiles) {
        try {
            List<Map<String, Object>> list = new ArrayList<>();
            for (CareerMatchingProfile p : profiles) {
                Career c = p.getCareer();
                if (c == null) continue;

                Map<String, Object> cm = new LinkedHashMap<>();
                cm.put("careerId", c.getId());
                cm.put("title", c.getTitle());

                // Required skills
                List<Map<String, Object>> reqSkills = new ArrayList<>();
                if (c.getRequiredSkills() != null) {
                    for (CareerSkillRequirement csr : c.getRequiredSkills()) {
                        Map<String, Object> r = new LinkedHashMap<>();
                        r.put("skillId", csr.getSkill() != null ? csr.getSkill().getId() : "");
                        r.put("skillName", csr.getSkill() != null ? csr.getSkill().getName() : "");
                        r.put("requiredLevel", csr.getRequiredLevel() != null ? csr.getRequiredLevel() : 1);
                        r.put("isEssential", Boolean.TRUE.equals(csr.getIsEssential()));
                        reqSkills.add(r);
                    }
                }
                cm.put("requiredSkills", reqSkills);

                // Orientation expectations
                List<Map<String, Object>> orList = new ArrayList<>();
                if (p.getOrientationProfiles() != null) {
                    for (CareerOrientationProfile cop : p.getOrientationProfiles()) {
                        Map<String, Object> o = new LinkedHashMap<>();
                        o.put("dimension", cop.getDimension() != null ? cop.getDimension() : "");
                        o.put("expectedScore", cop.getExpectedScore());
                        o.put("importanceWeight", cop.getImportanceWeight());
                        orList.add(o);
                    }
                }
                cm.put("orientationProfiles", orList);

                // Education expectations
                List<Map<String, Object>> eduList = new ArrayList<>();
                if (p.getEducationProfiles() != null) {
                    for (CareerEducationProfile cep : p.getEducationProfiles()) {
                        Map<String, Object> ed = new LinkedHashMap<>();
                        ed.put("fieldOfStudy", cep.getFieldOfStudy());
                        ed.put("relevanceTier", cep.getRelevanceTier());
                        ed.put("relevanceScore", cep.getRelevanceScore());
                        eduList.add(ed);
                    }
                }
                cm.put("educationProfiles", eduList);

                // Transferable roles
                List<Map<String, Object>> roleList = new ArrayList<>();
                if (p.getTransferableRoles() != null) {
                    for (CareerTransferableRole ctr : p.getTransferableRoles()) {
                        Map<String, Object> tr = new LinkedHashMap<>();
                        tr.put("roleTitle", ctr.getRoleTitle());
                        tr.put("relevanceScore", ctr.getRelevanceScore());
                        tr.put("transferRationale", ctr.getTransferRationale());
                        roleList.add(tr);
                    }
                }
                cm.put("transferableRoles", roleList);

                list.add(cm);
            }
            return objectMapper.writeValueAsString(list);
        } catch (Exception e) {
            log.error("Failed to capture career requirements snapshot: {}", e.getMessage(), e);
            return "[]";
        }
    }

    /**
     * Canonical matching configuration snapshot for v5.
     */
    public Map<String, Object> captureConfigMap() {
        MatchingConfiguration mc = matchingConfigGovernanceService != null
                ? matchingConfigGovernanceService.getActiveConfiguration()
                : null;

        Map<String, Object> config = new LinkedHashMap<>();
        config.put("algorithmVersion", mc != null ? mc.getAlgorithmVersion() : CareerMatchingEngineV5.ALGORITHM_VERSION);
        config.put("configVersion", mc != null ? mc.getVersion() : "config-v5.0");
        config.put("schemaVersion", "v1.0");

        Map<String, Double> weights = new LinkedHashMap<>();
        weights.put("skill", mc != null ? mc.getSkillWeight().doubleValue() : CareerMatchingEngineV5.WEIGHT_SKILL);
        weights.put("interest", mc != null ? mc.getInterestWeight().doubleValue() : CareerMatchingEngineV5.WEIGHT_INTEREST);
        weights.put("orientation", mc != null ? mc.getOrientationWeight().doubleValue() : CareerMatchingEngineV5.WEIGHT_ORIENTATION);
        weights.put("experience", mc != null ? mc.getExperienceWeight().doubleValue() : CareerMatchingEngineV5.WEIGHT_EXPERIENCE);
        weights.put("education", mc != null ? mc.getEducationWeight().doubleValue() : CareerMatchingEngineV5.WEIGHT_EDUCATION);
        config.put("weights", weights);

        Map<String, Integer> thresholds = new LinkedHashMap<>();
        thresholds.put("strongFit", mc != null ? mc.getThresholdStrongFit() : CareerMatchingEngineV5.THRESHOLD_STRONG_FIT);
        thresholds.put("goodFit", mc != null ? mc.getThresholdGoodFit() : CareerMatchingEngineV5.THRESHOLD_GOOD_FIT);
        thresholds.put("possibleFit", mc != null ? mc.getThresholdPossibleFit() : CareerMatchingEngineV5.THRESHOLD_POSSIBLE_FIT);
        config.put("thresholds", thresholds);

        return config;
    }

    public String captureConfigSnapshotJson() {
        try {
            return objectMapper.writeValueAsString(captureConfigMap());
        } catch (Exception e) {
            return "{}";
        }
    }

    public String getActiveAlgorithmVersion() {
        return algorithmVersionRepository.findFirstByStatusOrderByReleasedAtDesc("ACTIVE")
                .map(AlgorithmVersion::getVersion)
                .orElse(CareerMatchingEngineV5.ALGORITHM_VERSION);
    }

    public String getActiveDatasetVersion() {
        return careerDatasetVersionRepository.findFirstByStatusOrderByPublishedAtDesc("ACTIVE")
                .map(CareerDatasetVersion::getVersion)
                .orElse("golden-2026.10");
    }

    public Optional<RecommendationRun> findCurrentRun(String userId) {
        return recommendationRunRepository.findFirstByUserIdAndStatusOrderByGeneratedAtDesc(userId, STATUS_CURRENT);
    }

    /**
     * Record a newly calculated recommendation run as immutable history.
     * Transitions previous CURRENT run to SUPERSEDED.
     */
    @Transactional
    public RecommendationRun recordSuccessfulRun(
            User user,
            UserCareerEvidence evidence,
            List<CareerMatchingProfile> profiles,
            List<CareerMatchingEngineV5.CareerFitResultV5> rankedCalculations,
            Map<String, Career> careerMap,
            String trigger
    ) {
        String userId = user.getId();
        String algorithmVersion = getActiveAlgorithmVersion();
        String datasetVersion = getActiveDatasetVersion();
        Map<String, Object> configMap = captureConfigMap();
        String configSnapshot = captureConfigSnapshotJson();
        String evidenceSnapshot = captureUserEvidenceSnapshot(evidence);
        String requirementsSnapshot = captureCareerRequirementsSnapshot(profiles);
        String fingerprint = computeInputFingerprint(evidence, algorithmVersion, datasetVersion, configMap);

        // Fetch existing CURRENT run for change detection and lifecycle transition
        Optional<RecommendationRun> prevRunOpt = findCurrentRun(userId);
        if (prevRunOpt.isEmpty()) {
            prevRunOpt = recommendationRunRepository.findFirstByUserIdOrderByGeneratedAtDesc(userId);
        }

        // Change explanation detection
        ChangeAnalysis analysis = detectChanges(prevRunOpt.orElse(null), algorithmVersion, datasetVersion, configSnapshot, evidence);

        // Transition any current runs to SUPERSEDED
        List<RecommendationRun> existingCurrentRuns = recommendationRunRepository.findByUserIdAndStatus(userId, STATUS_CURRENT);
        for (RecommendationRun r : existingCurrentRuns) {
            r.setStatus(STATUS_SUPERSEDED);
            recommendationRunRepository.save(r);
        }

        // Top career details
        CareerMatchingEngineV5.CareerFitResultV5 topResult = rankedCalculations.isEmpty() ? null : rankedCalculations.get(0);
        String topCareerId = topResult != null ? topResult.getCareerId() : null;
        String topCareerTitle = topResult != null ? topResult.getCareerTitle() : null;
        Integer topFitScore = topResult != null ? topResult.getFitScore() : null;
        String topConfidence = topResult != null ? topResult.getConfidence() : null;

        String changedDimsJson;
        try {
            changedDimsJson = objectMapper.writeValueAsString(analysis.changedDimensions);
        } catch (Exception e) {
            changedDimsJson = "[]";
        }

        String runId = UUID.randomUUID().toString();
        RecommendationRun run = RecommendationRun.builder()
                .id(runId)
                .user(user)
                .algorithmVersion(algorithmVersion)
                .datasetVersion(datasetVersion)
                .configSnapshot(configSnapshot)
                .evidenceSnapshot(evidenceSnapshot)
                .requirementsSnapshot(requirementsSnapshot)
                .inputFingerprint(fingerprint)
                .trigger(trigger != null ? trigger : TRIGGER_INITIAL_EVALUATION)
                .status(STATUS_CURRENT)
                .resultCount(rankedCalculations.size())
                .topCareerId(topCareerId)
                .topCareerTitle(topCareerTitle)
                .topFitScore(topFitScore)
                .topConfidence(topConfidence)
                .changeType(analysis.changeType)
                .changedDimensions(changedDimsJson)
                .generatedAt(LocalDateTime.now())
                .build();

        run = recommendationRunRepository.save(run);

        // Create immutable child RecommendationResult records
        List<RecommendationResult> resultsToSave = new ArrayList<>();
        List<CareerMatchResult> projectionUpdates = new ArrayList<>();

        for (int i = 0; i < rankedCalculations.size(); i++) {
            CareerMatchingEngineV5.CareerFitResultV5 calc = rankedCalculations.get(i);
            Career career = careerMap.get(calc.getCareerId());
            if (career == null) continue;

            int rank = i + 1;
            String strengthsJson;
            String gapsJson;
            String dimScoresJson;
            String dimExplJson;
            String confReasonsJson;

            try {
                strengthsJson = objectMapper.writeValueAsString(calc.getStrengths());
                gapsJson = objectMapper.writeValueAsString(calc.getGaps());
                dimScoresJson = objectMapper.writeValueAsString(calc.getDimensionScores());
                dimExplJson = objectMapper.writeValueAsString(calc.getDimensionExplanations());
                confReasonsJson = objectMapper.writeValueAsString(calc.getConfidenceReasons());
            } catch (Exception e) {
                strengthsJson = "[]";
                gapsJson = "[]";
                dimScoresJson = "{}";
                dimExplJson = "{}";
                confReasonsJson = "[]";
            }

            RecommendationResult res = RecommendationResult.builder()
                    .id(UUID.randomUUID().toString())
                    .run(run)
                    .career(career)
                    .careerTitle(calc.getCareerTitle())
                    .rankPosition(rank)
                    .fitScore(calc.getFitScore())
                    .fitLabel(calc.getFitLabel())
                    .confidence(calc.getConfidence())
                    .confidenceLabel(calc.getConfidenceLabel())
                    .recommendationLevel(calc.getRecommendationLevel())
                    .dimensionScores(dimScoresJson)
                    .dimensionExplanations(dimExplJson)
                    .confidenceReasons(confReasonsJson)
                    .keyStrengths(strengthsJson)
                    .keyGaps(gapsJson)
                    .fitReason(calc.getFitReason() != null ? calc.getFitReason() : "")
                    .evidenceCoverage(calc.getEvidenceCoverage())
                    .skillCoverage(calc.getSkillCoverage())
                    .assessedSkillsCount(calc.getAssessedSkillsCount())
                    .totalRequiredSkillsCount(calc.getTotalRequiredSkillsCount())
                    .isExcluded(calc.isExcluded())
                    .userPreference(calc.getUserPreference())
                    .algorithmVersion(algorithmVersion)
                    .build();

            resultsToSave.add(res);

            // Also maintain backwards-compatible projection row in career_match_results
            CareerMatchResult cmr = careerMatchResultRepository
                    .findByUserIdAndCareerId(userId, career.getId())
                    .orElseGet(() -> CareerMatchResult.builder()
                            .id(UUID.randomUUID().toString())
                            .user(user)
                            .career(career)
                            .build());

            cmr.setRun(run);
            cmr.setMatchScore(calc.getFitScore());
            cmr.setRankPosition(rank);
            cmr.setConfidenceLevel(calc.getConfidence());
            cmr.setFitReason(calc.getFitReason());
            cmr.setSystemCalculatedBadge(algorithmVersion);
            cmr.setKeyStrengthsJson(strengthsJson);
            cmr.setKeyGapsJson(gapsJson);
            cmr.setScoringVersion("v5.0");
            cmr.setConfigSnapshot(configSnapshot);
            cmr.setRequirementsSnapshot(requirementsSnapshot);
            projectionUpdates.add(cmr);
        }

        recommendationResultRepository.saveAll(resultsToSave);
        careerMatchResultRepository.saveAll(projectionUpdates);

        log.info("Recorded RecommendationRun {} for user {} [trigger={}, results={}]",
                run.getId(), userId, trigger, resultsToSave.size());

        return run;
    }

    /**
     * Map immutable results of a run into client CareerMatchResponse DTOs.
     */
    @Transactional(readOnly = true)
    public List<CareerMatchResponse> mapRunResultsToResponses(RecommendationRun run) {
        List<RecommendationResult> results = recommendationResultRepository
                .findByRunIdAndIsExcludedFalseOrderByRankPositionAsc(run.getId());

        List<CareerMatchResponse> responses = new ArrayList<>();
        for (RecommendationResult r : results) {
            Map<String, Double> dimensionScores = parseMapDouble(r.getDimensionScores());
            Map<String, String> dimensionExplanations = parseMapString(r.getDimensionExplanations());
            List<String> confidenceReasons = parseListString(r.getConfidenceReasons());
            List<String> strengths = parseListString(r.getKeyStrengths());
            List<String> gaps = parseListString(r.getKeyGaps());

            responses.add(CareerMatchResponse.builder()
                    .careerId(r.getCareer().getId())
                    .careerTitle(r.getCareerTitle())
                    .career(careerMapper.toCareerResponse(r.getCareer()))
                    .fitScore(r.getFitScore())
                    .fitLabel(r.getFitLabel())
                    .confidence(r.getConfidence())
                    .confidenceLabel(r.getConfidenceLabel())
                    .recommendationLevel(r.getRecommendationLevel())
                    .dimensionScores(dimensionScores)
                    .dimensionExplanations(dimensionExplanations)
                    .confidenceReasons(confidenceReasons)
                    .strengths(strengths)
                    .gaps(gaps)
                    .evidenceCoverage(r.getEvidenceCoverage())
                    .skillCoverage(r.getSkillCoverage())
                    .assessedSkillsCount(r.getAssessedSkillsCount())
                    .totalRequiredSkillsCount(r.getTotalRequiredSkillsCount())
                    .algorithmVersion(r.getAlgorithmVersion())
                    .isExcluded(r.getIsExcluded())
                    .userPreference(r.getUserPreference())
                    .fitReason(r.getFitReason())
                    // Backward compatibility aliases
                    .matchScore(r.getFitScore())
                    .readinessScore((int) Math.round(r.getSkillCoverage()))
                    .isRecommended(!r.getIsExcluded() && !"INSUFFICIENT_EVIDENCE".equalsIgnoreCase(r.getRecommendationLevel()) && r.getFitScore() >= CareerMatchingEngineV5.THRESHOLD_POSSIBLE_FIT)
                    .keyStrengths(strengths)
                    .keyGaps(gaps)
                    .confidenceLevel(r.getConfidence())
                    .systemCalculatedBadge(r.getAlgorithmVersion())
                    .build());
        }
        return responses;
    }

    /**
     * Retrieve paginated history of recommendation runs for a user.
     */
    @Transactional(readOnly = true)
    public Page<RecommendationRunSummaryResponse> getUserRecommendationHistory(String userId, Pageable pageable) {
        return recommendationRunRepository.findByUserIdOrderByGeneratedAtDesc(userId, pageable)
                .map(this::toSummaryResponse);
    }

    /**
     * Retrieve immutable details of a single recommendation run with ownership validation.
     */
    @Transactional(readOnly = true)
    public RecommendationRunDetailResponse getRunDetails(String userId, String runId) {
        return getRunDetails(userId, runId, false);
    }

    @Transactional(readOnly = true)
    public RecommendationRunDetailResponse getRunDetails(String userId, String runId, boolean isAdmin) {
        RecommendationRun run = recommendationRunRepository.findById(runId)
                .orElseThrow(() -> new ResourceNotFoundException("RecommendationRun", "id", runId));

        if (!isAdmin && !run.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You do not have permission to view recommendation run " + runId);
        }

        List<CareerMatchResponse> results = mapRunResultsToResponses(run);

        Map<String, Object> configMap = parseMapObject(run.getConfigSnapshot());
        Map<String, Object> evidenceMap = parseMapObject(run.getEvidenceSnapshot());
        List<Map<String, Object>> reqsList = parseListMapObject(run.getRequirementsSnapshot());
        List<String> changedDims = parseListString(run.getChangedDimensions());

        return RecommendationRunDetailResponse.builder()
                .runId(run.getId())
                .userId(run.getUser().getId())
                .algorithmVersion(run.getAlgorithmVersion())
                .datasetVersion(run.getDatasetVersion())
                .status(run.getStatus())
                .trigger(run.getTrigger())
                .resultCount(run.getResultCount())
                .topCareerId(run.getTopCareerId())
                .topCareerTitle(run.getTopCareerTitle())
                .topFitScore(run.getTopFitScore())
                .topConfidence(run.getTopConfidence())
                .changeType(run.getChangeType())
                .changedDimensions(changedDims)
                .generatedAt(run.getGeneratedAt())
                .inputFingerprint(run.getInputFingerprint())
                .results(results)
                .configSnapshot(configMap)
                .evidenceSnapshot(evidenceMap)
                .requirementsSnapshot(reqsList)
                .build();
    }

    @Transactional(readOnly = true)
    public RecommendationRunComparisonResponse compareRuns(String userId, String baseRunId, String targetRunId) {
        return compareRuns(userId, baseRunId, targetRunId, false);
    }

    @Transactional(readOnly = true)
    public RecommendationRunComparisonResponse compareRuns(String userId, String baseRunId, String targetRunId, boolean isAdmin) {
        RecommendationRun baseRun = recommendationRunRepository.findById(baseRunId)
                .orElseThrow(() -> new ResourceNotFoundException("RecommendationRun", "id", baseRunId));
        RecommendationRun targetRun = recommendationRunRepository.findById(targetRunId)
                .orElseThrow(() -> new ResourceNotFoundException("RecommendationRun", "id", targetRunId));

        if (!isAdmin && (!baseRun.getUser().getId().equals(userId) || !targetRun.getUser().getId().equals(userId))) {
            throw new AccessDeniedException("You do not have permission to compare these recommendation runs");
        }

        List<RecommendationResult> baseResults = recommendationResultRepository.findByRunId(baseRunId);
        List<RecommendationResult> targetResults = recommendationResultRepository.findByRunId(targetRunId);

        Map<String, RecommendationResult> baseMap = baseResults.stream()
                .collect(Collectors.toMap(r -> r.getCareer().getId(), r -> r, (a, b) -> a));
        Map<String, RecommendationResult> targetMap = targetResults.stream()
                .collect(Collectors.toMap(r -> r.getCareer().getId(), r -> r, (a, b) -> a));

        Set<String> allCareerIds = new LinkedHashSet<>();
        targetResults.forEach(r -> allCareerIds.add(r.getCareer().getId()));
        baseResults.forEach(r -> allCareerIds.add(r.getCareer().getId()));

        List<RankingChangeDto> rankingChanges = new ArrayList<>();
        for (String cId : allCareerIds) {
            RecommendationResult bRes = baseMap.get(cId);
            RecommendationResult tRes = targetMap.get(cId);

            String title = tRes != null ? tRes.getCareerTitle() : (bRes != null ? bRes.getCareerTitle() : cId);
            Integer bRank = bRes != null ? bRes.getRankPosition() : null;
            Integer tRank = tRes != null ? tRes.getRankPosition() : null;
            Integer bScore = bRes != null ? bRes.getFitScore() : null;
            Integer tScore = tRes != null ? tRes.getFitScore() : null;
            String bConf = bRes != null ? bRes.getConfidence() : null;
            String tConf = tRes != null ? tRes.getConfidence() : null;

            Integer rankDelta = (bRank != null && tRank != null) ? (bRank - tRank) : null; // Positive delta = improved rank
            Integer scoreDelta = (bScore != null && tScore != null) ? (tScore - bScore) : null;

            String status;
            if (bRes == null && tRes != null) {
                status = "NEW_ENTRY";
            } else if (bRes != null && tRes == null) {
                status = "DROPPED_OUT";
            } else if (rankDelta != null && rankDelta > 0) {
                status = "MOVED_UP";
            } else if (rankDelta != null && rankDelta < 0) {
                status = "MOVED_DOWN";
            } else {
                status = "UNCHANGED";
            }

            rankingChanges.add(RankingChangeDto.builder()
                    .careerId(cId)
                    .careerTitle(title)
                    .baseRank(bRank)
                    .targetRank(tRank)
                    .rankDelta(rankDelta)
                    .baseFitScore(bScore)
                    .targetFitScore(tScore)
                    .scoreDelta(scoreDelta)
                    .baseConfidence(bConf)
                    .targetConfidence(tConf)
                    .status(status)
                    .build());
        }

        // Sort comparison changes by target rank (or base rank if target null)
        rankingChanges.sort(Comparator.comparing(
                rc -> rc.getTargetRank() != null ? rc.getTargetRank() : 9999
        ));

        // Detect changed dimensions between base snapshot and target snapshot
        List<String> changedDims = detectSnapshotDifferences(baseRun.getEvidenceSnapshot(), targetRun.getEvidenceSnapshot());

        boolean topChanged = !Objects.equals(baseRun.getTopCareerId(), targetRun.getTopCareerId());

        StringBuilder summary = new StringBuilder();
        if (topChanged) {
            summary.append(String.format("Top career changed from '%s' (%d) to '%s' (%d). ",
                    baseRun.getTopCareerTitle(), baseRun.getTopFitScore(),
                    targetRun.getTopCareerTitle(), targetRun.getTopFitScore()));
        } else {
            summary.append(String.format("Top career '%s' maintained position (%d -> %d). ",
                    targetRun.getTopCareerTitle(), baseRun.getTopFitScore(), targetRun.getTopFitScore()));
        }
        if (!changedDims.isEmpty()) {
            summary.append("Detected evidence updates in: ").append(String.join(", ", changedDims)).append(".");
        } else {
            summary.append("Evidence remained constant.");
        }

        return RecommendationRunComparisonResponse.builder()
                .baseRunId(baseRunId)
                .targetRunId(targetRunId)
                .baseGeneratedAt(baseRun.getGeneratedAt())
                .targetGeneratedAt(targetRun.getGeneratedAt())
                .changeType(targetRun.getChangeType())
                .changedDimensions(changedDims)
                .rankingChanges(rankingChanges)
                .topCareerChanged(topChanged)
                .baseTopCareer(baseRun.getTopCareerTitle())
                .targetTopCareer(targetRun.getTopCareerTitle())
                .summary(summary.toString())
                .build();
    }

    private RecommendationRunSummaryResponse toSummaryResponse(RecommendationRun run) {
        List<String> changedDims = parseListString(run.getChangedDimensions());
        return RecommendationRunSummaryResponse.builder()
                .runId(run.getId())
                .userId(run.getUser().getId())
                .algorithmVersion(run.getAlgorithmVersion())
                .datasetVersion(run.getDatasetVersion())
                .status(run.getStatus())
                .trigger(run.getTrigger())
                .resultCount(run.getResultCount())
                .topCareerId(run.getTopCareerId())
                .topCareerTitle(run.getTopCareerTitle())
                .topFitScore(run.getTopFitScore())
                .topConfidence(run.getTopConfidence())
                .changeType(run.getChangeType())
                .changedDimensions(changedDims)
                .generatedAt(run.getGeneratedAt())
                .inputFingerprint(run.getInputFingerprint())
                .build();
    }

    private ChangeAnalysis detectChanges(
            RecommendationRun prevRun,
            String newAlgoVer,
            String newDatasetVer,
            String newConfigSnapshot,
            UserCareerEvidence newEvidence
    ) {
        if (prevRun == null) {
            return new ChangeAnalysis(CHANGE_INITIAL_RUN, Collections.emptyList());
        }

        List<String> changedDims = new ArrayList<>();
        boolean algoChanged = !Objects.equals(prevRun.getAlgorithmVersion(), newAlgoVer);
        boolean dataChanged = !Objects.equals(prevRun.getDatasetVersion(), newDatasetVer);
        boolean configChanged = !Objects.equals(prevRun.getConfigSnapshot(), newConfigSnapshot);

        // Compare previous evidence snapshot with new evidence
        Map<String, Object> prevEvMap = parseMapObject(prevRun.getEvidenceSnapshot());

        // Skills
        Map<String, Integer> prevSkills = new HashMap<>();
        List<?> prevSkillsList = (List<?>) prevEvMap.get("skills");
        if (prevSkillsList != null) {
            for (Object obj : prevSkillsList) {
                if (obj instanceof Map<?, ?> m) {
                    Object sId = m.get("skillId");
                    Object lvl = m.get("assessedLevel");
                    if (sId != null) {
                        prevSkills.put(sId.toString(), lvl != null ? ((Number) lvl).intValue() : null);
                    }
                }
            }
        }
        Map<String, Integer> currentSkills = new HashMap<>(newEvidence.getUserSkillMap() != null ? newEvidence.getUserSkillMap() : Collections.emptyMap());
        if (!Objects.equals(prevSkills, currentSkills)) {
            changedDims.add(DIM_SKILLS);
        }

        // Interests
        List<?> prevDomains = (List<?>) prevEvMap.get("interestDomains");
        Set<String> prevDomainSet = prevDomains != null ? prevDomains.stream().map(Object::toString).collect(Collectors.toSet()) : Collections.emptySet();
        Set<String> currentDomainSet = newEvidence.getInterestDomains() != null ? newEvidence.getInterestDomains() : Collections.emptySet();

        Map<String, String> prevPrefs = new HashMap<>();
        List<?> prevPrefsList = (List<?>) prevEvMap.get("careerPreferences");
        if (prevPrefsList != null) {
            for (Object obj : prevPrefsList) {
                if (obj instanceof Map<?, ?> m) {
                    Object cId = m.get("careerId");
                    Object pref = m.get("preference");
                    if (cId != null && pref != null) {
                        prevPrefs.put(cId.toString(), pref.toString());
                    }
                }
            }
        }
        Map<String, String> currentPrefs = new HashMap<>();
        if (newEvidence.getCareerPreferences() != null) {
            newEvidence.getCareerPreferences().forEach((k, v) -> currentPrefs.put(k, v != null ? v.name() : ""));
        }

        if (!Objects.equals(prevDomainSet, currentDomainSet) || !Objects.equals(prevPrefs, currentPrefs)) {
            changedDims.add(DIM_INTERESTS);
        }

        // Orientation
        Map<?, ?> prevOr = (Map<?, ?>) prevEvMap.get("workOrientation");
        Map<String, Double> prevOrMap = new HashMap<>();
        if (prevOr != null) {
            prevOr.forEach((k, v) -> prevOrMap.put(k.toString(), v != null ? ((Number) v).doubleValue() : 0.0));
        }
        Map<String, Double> currentOrMap = new HashMap<>();
        if (newEvidence.getOrientationScores() != null) {
            newEvidence.getOrientationScores().forEach((k, v) ->
                    currentOrMap.put(k, v != null ? Math.round(v * 100.0) / 100.0 : 0.0));
        }
        if (!Objects.equals(prevOrMap, currentOrMap)) {
            changedDims.add(DIM_ORIENTATION);
        }

        // Education & Experience & Intent
        User user = newEvidence.getUser();
        if (user != null) {
            String prevDegree = (String) prevEvMap.get("degreeLevel");
            String prevMajor = (String) prevEvMap.get("majorFieldOfStudy");
            if (!Objects.equals(prevDegree, user.getDegreeLevel()) || !Objects.equals(prevMajor, user.getMajorFieldOfStudy())) {
                changedDims.add(DIM_EDUCATION);
            }

            Integer prevExp = (Integer) prevEvMap.get("experienceYears");
            String prevJob = (String) prevEvMap.get("currentJobTitle");
            if (!Objects.equals(prevExp, user.getExperienceYears()) || !Objects.equals(prevJob, user.getCurrentJobTitle())) {
                changedDims.add(DIM_EXPERIENCE);
            }

            String prevGoal = (String) prevEvMap.get("careerGoal");
            if (!Objects.equals(prevGoal, user.getCareerGoal())) {
                changedDims.add(DIM_CAREER_INTENT);
            }
        }

        String changeType;
        if (algoChanged) {
            changeType = CHANGE_ALGORITHM;
        } else if (dataChanged) {
            changeType = CHANGE_CAREER_DATA;
        } else if (configChanged) {
            changeType = CHANGE_CONFIG;
        } else if (!changedDims.isEmpty()) {
            changeType = CHANGE_USER_EVIDENCE;
        } else {
            changeType = CHANGE_MANUAL;
        }

        return new ChangeAnalysis(changeType, changedDims);
    }

    private List<String> detectSnapshotDifferences(String baseSnapshotJson, String targetSnapshotJson) {
        List<String> dims = new ArrayList<>();
        Map<String, Object> base = parseMapObject(baseSnapshotJson);
        Map<String, Object> target = parseMapObject(targetSnapshotJson);

        if (!Objects.equals(base.get("skills"), target.get("skills"))) {
            dims.add(DIM_SKILLS);
        }
        if (!Objects.equals(base.get("interestDomains"), target.get("interestDomains")) ||
            !Objects.equals(base.get("careerPreferences"), target.get("careerPreferences"))) {
            dims.add(DIM_INTERESTS);
        }
        if (!Objects.equals(base.get("workOrientation"), target.get("workOrientation"))) {
            dims.add(DIM_ORIENTATION);
        }
        if (!Objects.equals(base.get("degreeLevel"), target.get("degreeLevel")) ||
            !Objects.equals(base.get("majorFieldOfStudy"), target.get("majorFieldOfStudy"))) {
            dims.add(DIM_EDUCATION);
        }
        if (!Objects.equals(base.get("experienceYears"), target.get("experienceYears")) ||
            !Objects.equals(base.get("currentJobTitle"), target.get("currentJobTitle"))) {
            dims.add(DIM_EXPERIENCE);
        }
        if (!Objects.equals(base.get("careerGoal"), target.get("careerGoal"))) {
            dims.add(DIM_CAREER_INTENT);
        }
        return dims;
    }

    private String normalizeString(String s) {
        return s != null ? s.trim().toLowerCase() : "";
    }

    private Map<String, Object> parseMapObject(String json) {
        if (json == null || json.isBlank()) return Collections.emptyMap();
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }

    private List<Map<String, Object>> parseListMapObject(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private Map<String, Double> parseMapDouble(String json) {
        if (json == null || json.isBlank()) return Collections.emptyMap();
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Double>>() {});
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }

    private Map<String, String> parseMapString(String json) {
        if (json == null || json.isBlank()) return Collections.emptyMap();
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, String>>() {});
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }

    private List<String> parseListString(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    @lombok.Value
    private static class ChangeAnalysis {
        String changeType;
        List<String> changedDimensions;
    }
}
