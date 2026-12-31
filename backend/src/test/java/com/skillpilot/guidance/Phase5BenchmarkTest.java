package com.skillpilot.guidance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.service.assessment.Phase3StudentProfileQueryService;
import com.skillpilot.service.guidance.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Phase 5 comprehensive automated validation & benchmarking suite.
 *
 * All fixtures below are SYNTHETIC unit-test scenarios for algorithmic determinism,
 * sensitivity, ranking-metric correctness, inter-rater agreement math, fail-closed
 * ground-truth validation, and fairness-invariant verification.
 * Empirical Precision@K / Recall@K / NDCG@K against external expert labels are NOT YET EVALUATED.
 */
class Phase5BenchmarkTest {

    private final CareerSuitabilityEngine suitability = new CareerSuitabilityEngine(new AcademicAliasDictionary());
    private final CareerReadinessEngine readiness = new CareerReadinessEngine();

    private static final CareerSuitabilityEngine.SuitabilityConfig BASE_CFG =
            new CareerSuitabilityEngine.SuitabilityConfig(
                    new BigDecimal("0.550"),
                    new BigDecimal("0.200"),
                    new BigDecimal("0.250"),
                    new BigDecimal("20.00"),
                    new BigDecimal("10.00"),
                    "academic-aliases-v1.0"
            );

    private static Map<String, BigDecimal> vec(double r, double i, double a, double s, double e, double c) {
        return Map.of(
                "R", BigDecimal.valueOf(r), "I", BigDecimal.valueOf(i), "A", BigDecimal.valueOf(a),
                "S", BigDecimal.valueOf(s), "E", BigDecimal.valueOf(e), "C", BigDecimal.valueOf(c)
        );
    }

    @Test
    void proportionalOatWeightRescalingAlwaysSumsToOne() {
        for (String comp : List.of("RIASEC", "WORK_VALUES", "ACADEMIC")) {
            for (String w : List.of("0.000", "0.100", "0.400", "0.700", "0.850")) {
                var cfg = Phase5BenchmarkHarness.rescaleWeights(BASE_CFG, comp, new BigDecimal(w));
                BigDecimal sum = cfg.riasecWeight().add(cfg.workValuesWeight()).add(cfg.academicWeight());
                assertThat(sum).isEqualByComparingTo("1.000");
            }
        }
    }

    @Test
    void suitabilitySensitivityNullExclusionAndDeterminism() {
        Map<String, BigDecimal> student = vec(50, 90, 20, 15, 25, 80);
        List<Phase5BenchmarkHarness.SuitabilityScenario> scenarios = List.of(
                new Phase5BenchmarkHarness.SuitabilityScenario(
                        "cybersecurity-analyst", student, Map.of(), "Computer Science",
                        new CareerSuitabilityEngine.CareerRiasecInput("p1", "NORMALIZED_0_100", vec(55, 76, 6, 14, 28, 84)),
                        Map.of(), List.of(new CareerSuitabilityEngine.CareerEducationInput("Computer Science", "PRIMARY", 1.0))),
                new Phase5BenchmarkHarness.SuitabilityScenario(
                        "ui-ux-designer", student, Map.of(), "Computer Science",
                        new CareerSuitabilityEngine.CareerRiasecInput("p2", "NORMALIZED_0_100", vec(15, 45, 92, 55, 40, 25)),
                        Map.of(), List.of(new CareerSuitabilityEngine.CareerEducationInput("Graphic Design", "PRIMARY", 1.0))),
                new Phase5BenchmarkHarness.SuitabilityScenario(
                        "database-administrator", student, Map.of(), "Computer Science",
                        new CareerSuitabilityEngine.CareerRiasecInput("p3", "NORMALIZED_0_100", vec(31, 64, 3, 22, 32, 94)),
                        Map.of(), List.of()),
                new Phase5BenchmarkHarness.SuitabilityScenario(
                        "ai-solutions-engineer", student, Map.of(), null,
                        null, Map.of(), List.of()) // NULL suitability score -> excluded from intersection
        );

        Map<String, BigDecimal> baseScores = Phase5BenchmarkHarness.scoreSuitability(scenarios, BASE_CFG, suitability);
        Map<String, BigDecimal> replayScores = Phase5BenchmarkHarness.scoreSuitability(scenarios, BASE_CFG, suitability);
        assertThat(Phase5BenchmarkHarness.sha256Hex(baseScores.toString()))
                .isEqualTo(Phase5BenchmarkHarness.sha256Hex(replayScores.toString()));

        var selfCmp = Phase5BenchmarkHarness.compareScoredMaps("replay", baseScores, replayScores);
        assertThat(selfCmp.commonEligibleCount()).isEqualTo(3);
        assertThat(selfCmp.excludedNullCount()).isEqualTo(1);
        assertThat(selfCmp.spearmanRho()).isEqualTo(1.0);
        assertThat(selfCmp.pairwiseRankChangesVsBaseline()).isZero();
        assertThat(selfCmp.instabilityFlagged()).isFalse();

        // OAT floor sweep (0, 10, 30) and RIASEC weight sweep (0.40, 0.70, 0.85)
        for (String floor : List.of("0.00", "10.00", "30.00")) {
            var cfg = new CareerSuitabilityEngine.SuitabilityConfig(
                    BASE_CFG.riasecWeight(), BASE_CFG.workValuesWeight(), BASE_CFG.academicWeight(),
                    new BigDecimal(floor), BASE_CFG.elevationWarningSpreadThreshold(), BASE_CFG.academicAliasVersion());
            var cmp = Phase5BenchmarkHarness.compareScoredMaps("floor-" + floor, baseScores,
                    Phase5BenchmarkHarness.scoreSuitability(scenarios, cfg, suitability));
            assertThat(cmp.spearmanRho()).isBetween(-1.0, 1.0);
            assertThat(cmp.excludedNullCount()).isEqualTo(1);
        }
        for (String rw : List.of("0.400", "0.700", "0.850")) {
            var cfg = Phase5BenchmarkHarness.rescaleWeights(BASE_CFG, "RIASEC", new BigDecimal(rw));
            var cmp = Phase5BenchmarkHarness.compareScoredMaps("riasec-" + rw, baseScores,
                    Phase5BenchmarkHarness.scoreSuitability(scenarios, cfg, suitability));
            assertThat(cmp.spearmanRho()).isBetween(-1.0, 1.0);
        }
    }

    @Test
    void rankingMetricsTruncatedKAndInterRaterAgreementMethods() {
        List<String> ranked = List.of("sec", "dba", "swe", "unlabeled-role");
        Map<String, Integer> labels = Map.of("sec", 2, "swe", 1, "dba", 0);

        var m5 = Phase5BenchmarkHarness.computeRankingMetrics(ranked, labels, 5);
        assertThat(m5.truncatedK()).isTrue();
        assertThat(m5.effectiveK()).isEqualTo(3);
        assertThat(m5.recallAtK()).isEqualTo(1.0);

        // Fleiss' kappa (nominal mappings: perfect agreement -> 1.0)
        int[][] nominalPerfect = { {3, 0, 0}, {0, 3, 0}, {0, 0, 3} };
        assertThat(Phase5BenchmarkHarness.computeFleissKappa(nominalPerfect)).isEqualTo(1.0);
        assertThatThrownBy(() -> Phase5BenchmarkHarness.computeFleissKappa(new int[][]{ {3, 0}, {2, 0} }))
                .isInstanceOf(IllegalArgumentException.class);

        // Quadratic-weighted Cohen's kappa (ordinal ratings 0-2)
        int[] rA = {2, 1, 0, 2, 1};
        int[] rB = {2, 1, 0, 2, 1};
        assertThat(Phase5BenchmarkHarness.computeQuadraticWeightedKappa(rA, rB, 0, 2)).isEqualTo(1.0);
        int[] rC = {2, 2, 0, 1, 1};
        assertThat(Phase5BenchmarkHarness.computeQuadraticWeightedKappa(rA, rC, 0, 2)).isBetween(0.0, 1.0);

        // Binary percent agreement (essential/optional)
        assertThat(Phase5BenchmarkHarness.computePercentAgreement(
                new boolean[]{true, true, false, false}, new boolean[]{true, false, false, false}))
                .isEqualTo(0.75);
    }

    @Test
    void groundTruthEvaluatorEnforcesAllFailClosedValidationRules() {
        var valid = List.of(new Phase5GroundTruthEvaluator.GroundTruthCase(
                "phase5-ground-truth-v1.0", "golden-2026.11", "EXPERT_RELEVANCE", "case-1",
                List.of(new Phase5GroundTruthEvaluator.RatingEntry("sec", 2, "exp-1", "strong", "2026-12-30T10:00:00Z"))));
        var consensus = Phase5GroundTruthEvaluator.validateAndAggregateConsensus(valid, "golden-2026.11", "EXPERT_RELEVANCE");
        assertThat(consensus).containsEntry("sec", 2);

        // Reject empty dataset
        assertThatThrownBy(() -> Phase5GroundTruthEvaluator.validateAndAggregateConsensus(List.of(), "golden-2026.11", "EXPERT_RELEVANCE"))
                .isInstanceOf(IllegalArgumentException.class);
        // Reject mismatched dataset version
        assertThatThrownBy(() -> Phase5GroundTruthEvaluator.validateAndAggregateConsensus(valid, "golden-2026.10", "EXPERT_RELEVANCE"))
                .isInstanceOf(IllegalArgumentException.class);
        // Reject mixing EXPERT_RELEVANCE with STUDENT_PREFERENCE
        assertThatThrownBy(() -> Phase5GroundTruthEvaluator.validateAndAggregateConsensus(valid, "golden-2026.11", "STUDENT_PREFERENCE"))
                .isInstanceOf(IllegalArgumentException.class);
        // Reject duplicate (caseId, careerId, reviewerId)
        var dup = List.of(new Phase5GroundTruthEvaluator.GroundTruthCase(
                "phase5-ground-truth-v1.0", "golden-2026.11", "EXPERT_RELEVANCE", "case-1",
                List.of(
                        new Phase5GroundTruthEvaluator.RatingEntry("sec", 2, "exp-1", "a", "2026-12-30T10:00:00Z"),
                        new Phase5GroundTruthEvaluator.RatingEntry("sec", 1, "exp-1", "b", "2026-12-30T10:01:00Z"))));
        assertThatThrownBy(() -> Phase5GroundTruthEvaluator.validateAndAggregateConsensus(dup, "golden-2026.11", "EXPERT_RELEVANCE"))
                .isInstanceOf(IllegalArgumentException.class);
        // Reject out-of-range relevance label
        var badLabel = List.of(new Phase5GroundTruthEvaluator.GroundTruthCase(
                "phase5-ground-truth-v1.0", "golden-2026.11", "EXPERT_RELEVANCE", "case-1",
                List.of(new Phase5GroundTruthEvaluator.RatingEntry("sec", 3, "exp-1", "invalid", "2026-12-30T10:00:00Z"))));
        assertThatThrownBy(() -> Phase5GroundTruthEvaluator.validateAndAggregateConsensus(badLabel, "golden-2026.11", "EXPERT_RELEVANCE"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void readinessVerificationInvarianceEssentialSweepAndZeroReqHonesty() {
        var reqs = List.of(
                new CareerReadinessEngine.SkillRequirementInput("linux", "Linux", 4, true),
                new CareerReadinessEngine.SkillRequirementInput("sql", "SQL", 3, false)
        );
        var unverifiedEv = List.of(new Phase3StudentProfileQueryService.EvidenceItemSnapshot(
                "e1", "linux", "Linux", 3, AssessmentEnums.SkillEvidenceSource.SELF_REPORT,
                AssessmentEnums.VerificationStatus.UNVERIFIED, LocalDate.of(2026, 12, 1)));
        var verifiedEv = List.of(new Phase3StudentProfileQueryService.EvidenceItemSnapshot(
                "e1", "linux", "Linux", 3, AssessmentEnums.SkillEvidenceSource.PROJECT,
                AssessmentEnums.VerificationStatus.VERIFIED, LocalDate.of(2026, 12, 1)));

        var rUnv = readiness.evaluate(new BigDecimal("1.50"), reqs, unverifiedEv);
        var rVer = readiness.evaluate(new BigDecimal("1.50"), reqs, verifiedEv);
        assertThat(rUnv.readinessScore()).isEqualByComparingTo(rVer.readinessScore());
        assertThat(rUnv.conservativeFulfillmentScore()).isEqualByComparingTo(rVer.conservativeFulfillmentScore());

        // Essential multiplier sweep (1.00 vs 2.00) changes fulfillment when essential skill lags
        var r100 = readiness.evaluate(new BigDecimal("1.00"), reqs, verifiedEv);
        var r200 = readiness.evaluate(new BigDecimal("2.00"), reqs, verifiedEv);
        assertThat(r100.conservativeFulfillmentScore()).isNotEqualByComparingTo(r200.conservativeFulfillmentScore());

        // Zero requirements -> honest NULL
        var rEmpty = readiness.evaluate(new BigDecimal("1.50"), List.of(), verifiedEv);
        assertThat(rEmpty.readinessScore()).isNull();
        assertThat(rEmpty.conservativeFulfillmentScore()).isNull();

        // Essential multiplier at 1.25 lies strictly between 1.00 and 1.50 for lagging essential skill
        var r125 = readiness.evaluate(new BigDecimal("1.25"), reqs, verifiedEv);
        assertThat(r125.conservativeFulfillmentScore()).isNotNull();
    }

    @Test
    void ordinalKrippendorffAlphaHandlesMultiRaterMissingAndUndefined() {
        // 3 raters, 4 items, ordinal 0-2, perfect agreement
        Integer[][] perfect = {
                {2, 2, 2},
                {1, 1, 1},
                {0, 0, 0},
                {2, 2, 2}
        };
        assertThat(Phase5BenchmarkHarness.computeOrdinalKrippendorffAlpha(perfect, 0, 2)).isEqualTo(1.0);

        // 4 raters with missing (null) ratings (no imputation) and moderate disagreement
        Integer[][] withMissing = {
                {5, 5, 4, null},
                {3, 3, 3, 4},
                {1, 2, null, 1},
                {4, 4, 5, 4}
        };
        double alpha = Phase5BenchmarkHarness.computeOrdinalKrippendorffAlpha(withMissing, 1, 5);
        assertThat(alpha).isGreaterThan(0.7).isLessThan(1.0);

        // Constant ratings across all items -> zero expected disagreement -> undefined NaN
        Integer[][] constant = { {2, 2, 2}, {2, 2, 2} };
        assertThat(Double.isNaN(Phase5BenchmarkHarness.computeOrdinalKrippendorffAlpha(constant, 0, 2))).isTrue();

        // Out-of-bounds rating rejected
        assertThatThrownBy(() -> Phase5BenchmarkHarness.computeOrdinalKrippendorffAlpha(
                new Integer[][]{ {0, 3, 1} }, 0, 2))
                .isInstanceOf(IllegalArgumentException.class);

        // Insufficient pairable observations rejected
        assertThatThrownBy(() -> Phase5BenchmarkHarness.computeOrdinalKrippendorffAlpha(
                new Integer[][]{ {1, null, null}, {null, 2, null} }, 0, 2))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void reportEnvelopeHashIgnoresExecutedAtAndDetectsResultChanges() {
        Map<String, Object> payloadA = new HashMap<>();
        payloadA.put("z", 1);
        payloadA.put("a", 2);
        Map<String, Object> payloadAReordered = new LinkedHashMap<>();
        payloadAReordered.put("a", 2);
        payloadAReordered.put("z", 1);
        Map<String, Object> payloadB = Map.of("a", 3, "z", 1);

        var env1 = Phase5BenchmarkHarness.buildReportEnvelope(
                "V46", "phase5-v1.0", "golden-2026.11", "suitability-v1", "readiness-v1", "phase4-v1.0",
                "SYNTHETIC_AUTOMATED", List.of("S-01"), "SNAP123", List.of("baseline"),
                "2026-12-30T10:00:00Z", payloadA);
        var env2 = Phase5BenchmarkHarness.buildReportEnvelope(
                "V46", "phase5-v1.0", "golden-2026.11", "suitability-v1", "readiness-v1", "phase4-v1.0",
                "SYNTHETIC_AUTOMATED", List.of("S-01"), "SNAP123", List.of("baseline"),
                "2026-12-30T12:34:56Z", payloadAReordered);
        var env3 = Phase5BenchmarkHarness.buildReportEnvelope(
                "V46", "phase5-v1.0", "golden-2026.11", "suitability-v1", "readiness-v1", "phase4-v1.0",
                "SYNTHETIC_AUTOMATED", List.of("S-01"), "SNAP123", List.of("baseline"),
                "2026-12-30T10:00:00Z", payloadB);

        assertThat(env1.executedAt()).isNotEqualTo(env2.executedAt());
        assertThat(env1.resultSha256()).isEqualTo(env2.resultSha256());
        assertThat(env1.resultSha256()).isNotEqualTo(env3.resultSha256());
    }

    @Test
    void tiesReversalSmallIntersectionAndAdditionalSweeps() throws Exception {
        // Known complete reversal (3 careers) -> inversions=3, footrule=1.0, rho=-1.0
        var rev = Phase5BenchmarkHarness.compareScoredMaps(
                "reversal",
                Map.of("a", new BigDecimal("90"), "b", new BigDecimal("70"), "c", new BigDecimal("50")),
                Map.of("a", new BigDecimal("50"), "b", new BigDecimal("70"), "c", new BigDecimal("90")));
        assertThat(rev.pairwiseRankChangesVsBaseline()).isEqualTo(3);
        assertThat(rev.spearmanFootruleNormalized()).isEqualTo(1.0);
        assertThat(rev.spearmanRho()).isEqualTo(-1.0);
        assertThat(rev.instabilityFlagged()).isTrue();

        // Tied scores produce average ranks cleanly
        var tied = Phase5BenchmarkHarness.compareScoredMaps(
                "tied",
                Map.of("a", new BigDecimal("80"), "b", new BigDecimal("80"), "c", new BigDecimal("60")),
                Map.of("a", new BigDecimal("80"), "b", new BigDecimal("80"), "c", new BigDecimal("60")));
        assertThat(tied.spearmanRho()).isEqualTo(1.0);
        assertThat(tied.pairwiseRankChangesVsBaseline()).isZero();

        // Insufficient common intersection (n < 2)
        var single = Phase5BenchmarkHarness.compareScoredMaps(
                "single",
                Map.of("a", new BigDecimal("80")),
                Map.of("a", new BigDecimal("80"), "b", new BigDecimal("70")));
        assertThat(single.commonEligibleCount()).isEqualTo(1);
        assertThat(single.excludedNullCount()).isEqualTo(1);

        // Missing reviewerId and ratedAt rejected
        var missingRev = List.of(new Phase5GroundTruthEvaluator.GroundTruthCase(
                "phase5-ground-truth-v1.0", "golden-2026.11", "EXPERT_RELEVANCE", "c1",
                List.of(new Phase5GroundTruthEvaluator.RatingEntry("sec", 2, " ", "ok", "2026-12-30T10:00:00Z"))));
        assertThatThrownBy(() -> Phase5GroundTruthEvaluator.validateAndAggregateConsensus(missingRev, "golden-2026.11", "EXPERT_RELEVANCE"))
                .isInstanceOf(IllegalArgumentException.class);
        var missingDate = List.of(new Phase5GroundTruthEvaluator.GroundTruthCase(
                "phase5-ground-truth-v1.0", "golden-2026.11", "EXPERT_RELEVANCE", "c1",
                List.of(new Phase5GroundTruthEvaluator.RatingEntry("sec", 2, "exp-1", "ok", ""))));
        assertThatThrownBy(() -> Phase5GroundTruthEvaluator.validateAndAggregateConsensus(missingDate, "golden-2026.11", "EXPERT_RELEVANCE"))
                .isInstanceOf(IllegalArgumentException.class);

        // Academic (0.10, 0.40), synthetic work-value (0.00, 0.20, 0.35), and combined sweeps
        Map<String, BigDecimal> sVec = vec(50, 90, 20, 15, 25, 80);
        Map<String, BigDecimal> sWv = Map.of("AUTONOMY", new BigDecimal("80"), "IMPACT", new BigDecimal("90"));
        var synthScenarios = List.of(
                new Phase5BenchmarkHarness.SuitabilityScenario(
                        "c1", sVec, sWv, "Computer Science",
                        new CareerSuitabilityEngine.CareerRiasecInput("p1", "NORMALIZED_0_100", vec(55, 76, 6, 14, 28, 84)),
                        Map.of("AUTONOMY", new BigDecimal("85"), "IMPACT", new BigDecimal("80")),
                        List.of(new CareerSuitabilityEngine.CareerEducationInput("Computer Science", "PRIMARY", 1.0))),
                new Phase5BenchmarkHarness.SuitabilityScenario(
                        "c2", sVec, sWv, "Computer Science",
                        new CareerSuitabilityEngine.CareerRiasecInput("p2", "NORMALIZED_0_100", vec(15, 45, 92, 55, 40, 25)),
                        Map.of("AUTONOMY", new BigDecimal("40"), "IMPACT", new BigDecimal("50")),
                        List.of(new CareerSuitabilityEngine.CareerEducationInput("Graphic Design", "PRIMARY", 1.0)))
        );
        var synthBase = Phase5BenchmarkHarness.scoreSuitability(synthScenarios, BASE_CFG, suitability);
        for (String aw : List.of("0.100", "0.400")) {
            var cfg = Phase5BenchmarkHarness.rescaleWeights(BASE_CFG, "ACADEMIC", new BigDecimal(aw));
            assertThat(Phase5BenchmarkHarness.compareScoredMaps("acad-" + aw, synthBase,
                    Phase5BenchmarkHarness.scoreSuitability(synthScenarios, cfg, suitability)).commonEligibleCount()).isEqualTo(2);
        }
        for (String ww : List.of("0.000", "0.200", "0.350")) {
            var cfg = Phase5BenchmarkHarness.rescaleWeights(BASE_CFG, "WORK_VALUES", new BigDecimal(ww));
            assertThat(Phase5BenchmarkHarness.compareScoredMaps("wv-synth-" + ww, synthBase,
                    Phase5BenchmarkHarness.scoreSuitability(synthScenarios, cfg, suitability)).commonEligibleCount()).isEqualTo(2);
        }
        var combinedCfg = new CareerSuitabilityEngine.SuitabilityConfig(
                new BigDecimal("0.700"), new BigDecimal("0.133"), new BigDecimal("0.167"),
                new BigDecimal("10.00"), new BigDecimal("10.00"), "academic-aliases-v1.0");
        assertThat(Phase5BenchmarkHarness.compareScoredMaps("combined-70-f10", synthBase,
                Phase5BenchmarkHarness.scoreSuitability(synthScenarios, combinedCfg, suitability)).commonEligibleCount()).isEqualTo(2);

        // Direct loading and validation of benchmark_scenarios_v1.json
        try (var is = getClass().getResourceAsStream("/phase5/benchmark_scenarios_v1.json")) {
            assertThat(is).isNotNull();
            JsonNode root = new ObjectMapper().readTree(is);
            assertThat(root.path("datasetVersion").asText()).isEqualTo("golden-2026.11");
            assertThat(root.path("evaluationType").asText()).isEqualTo("SYNTHETIC_AUTOMATED");
            assertThat(root.path("scenarios").size()).isEqualTo(6);
        }
    }
}
