package com.skillpilot.service.guidance;

import java.util.*;

/**
 * Fail-closed validator & evaluator for externally supplied Phase 5 ground-truth labels.
 *
 * Strictly separates EXPERT_RELEVANCE from STUDENT_PREFERENCE, rejects invalid/duplicate/
 * incomplete/mismatched records, and NEVER treats missing relevance labels as zero.
 */
public final class Phase5GroundTruthEvaluator {

    public static final Set<String> SUPPORTED_EVAL_TYPES = Set.of("EXPERT_RELEVANCE", "STUDENT_PREFERENCE");
    public static final String EXPECTED_SCHEMA_VERSION = "phase5-ground-truth-v1.0";

    private Phase5GroundTruthEvaluator() {}

    public record RatingEntry(String careerId, Integer relevanceLabel, String reviewerId, String rationale, String ratedAt) {}

    public record GroundTruthCase(
            String schemaVersion,
            String datasetVersion,
            String evaluationType,
            String caseId,
            List<RatingEntry> ratings
    ) {}

    public static Map<String, Integer> validateAndAggregateConsensus(
            List<GroundTruthCase> cases,
            String expectedDatasetVersion,
            String expectedEvalType
    ) {
        if (cases == null || cases.isEmpty()) {
            throw new IllegalArgumentException("Ground-truth dataset is empty.");
        }
        if (expectedEvalType == null || !SUPPORTED_EVAL_TYPES.contains(expectedEvalType)) {
            throw new IllegalArgumentException("Unsupported evaluationType: " + expectedEvalType);
        }

        Map<String, List<Integer>> byCareer = new LinkedHashMap<>();
        Set<String> seenKeys = new HashSet<>();

        for (GroundTruthCase c : cases) {
            if (c == null) throw new IllegalArgumentException("Null ground-truth case.");
            if (!EXPECTED_SCHEMA_VERSION.equals(c.schemaVersion())) {
                throw new IllegalArgumentException("Unsupported schemaVersion: " + c.schemaVersion());
            }
            if (isBlank(c.datasetVersion()) || !c.datasetVersion().equals(expectedDatasetVersion)) {
                throw new IllegalArgumentException("Dataset version mismatch: expected " + expectedDatasetVersion + ", got " + c.datasetVersion());
            }
            if (isBlank(c.evaluationType()) || !c.evaluationType().equals(expectedEvalType)) {
                throw new IllegalArgumentException("Evaluation type mismatch: expected " + expectedEvalType + ", got " + c.evaluationType());
            }
            if (isBlank(c.caseId())) {
                throw new IllegalArgumentException("Missing caseId.");
            }
            if (c.ratings() == null || c.ratings().isEmpty()) {
                throw new IllegalArgumentException("Case [" + c.caseId() + "] contains no ratings.");
            }

            for (RatingEntry r : c.ratings()) {
                if (r == null) throw new IllegalArgumentException("Null rating entry in case [" + c.caseId() + "].");
                if (isBlank(r.careerId()) || isBlank(r.reviewerId()) || isBlank(r.ratedAt())) {
                    throw new IllegalArgumentException("Missing required careerId/reviewerId/ratedAt in case [" + c.caseId() + "].");
                }
                if (r.relevanceLabel() == null || r.relevanceLabel() < 0 || r.relevanceLabel() > 2) {
                    throw new IllegalArgumentException("Invalid relevanceLabel in case [" + c.caseId() + "]: must be 0, 1, or 2.");
                }
                String key = c.caseId() + "|" + r.careerId() + "|" + r.reviewerId();
                if (!seenKeys.add(key)) {
                    throw new IllegalArgumentException("Duplicate rating key: " + key);
                }
                byCareer.computeIfAbsent(r.careerId(), ignored -> new ArrayList<>()).add(r.relevanceLabel());
            }
        }

        // Rounded mean consensus across explicitly labeled reviewers (never imputes missing as 0)
        Map<String, Integer> consensus = new LinkedHashMap<>();
        for (var e : byCareer.entrySet()) {
            double avg = e.getValue().stream().mapToInt(Integer::intValue).average().orElse(0.0);
            consensus.put(e.getKey(), (int) Math.round(avg));
        }
        return consensus;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
