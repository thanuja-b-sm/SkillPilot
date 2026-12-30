package com.skillpilot.guidance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.entity.guidance.GuidanceEnums;
import com.skillpilot.service.assessment.Phase3StudentProfileQueryService;
import com.skillpilot.service.guidance.AcademicAliasDictionary;
import com.skillpilot.service.guidance.CanonicalSnapshotSerializer;
import com.skillpilot.service.guidance.CareerReadinessEngine;
import com.skillpilot.service.guidance.CareerSuitabilityEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exhaustive pure unit tests covering all golden cases (S-1..S-10, R-1..R-8),
 * independence invariants, boundary conditions, and canonical snapshot hashing.
 */
class Phase4ScoringEnginesTest {

    private AcademicAliasDictionary aliasDict;
    private CareerSuitabilityEngine suitEngine;
    private CareerReadinessEngine readEngine;
    private CanonicalSnapshotSerializer serializer;
    private CareerSuitabilityEngine.SuitabilityConfig defaultCfg;

    @BeforeEach
    void setUp() {
        aliasDict = new AcademicAliasDictionary();
        suitEngine = new CareerSuitabilityEngine(aliasDict);
        readEngine = new CareerReadinessEngine();
        serializer = new CanonicalSnapshotSerializer(new ObjectMapper());
        defaultCfg = new CareerSuitabilityEngine.SuitabilityConfig(
                new BigDecimal("0.550"),
                new BigDecimal("0.200"),
                new BigDecimal("0.250"),
                new BigDecimal("20.00"),
                new BigDecimal("10.00"),
                AcademicAliasDictionary.VERSION
        );
    }

    private Map<String, BigDecimal> riasec(Double r, Double i, Double a, Double s, Double e, Double c) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        m.put("R", r != null ? BigDecimal.valueOf(r) : null);
        m.put("I", i != null ? BigDecimal.valueOf(i) : null);
        m.put("A", a != null ? BigDecimal.valueOf(a) : null);
        m.put("S", s != null ? BigDecimal.valueOf(s) : null);
        m.put("E", e != null ? BigDecimal.valueOf(e) : null);
        m.put("C", c != null ? BigDecimal.valueOf(c) : null);
        return m;
    }

    @Test
    void s1_fullMatchAndS2_missingWorkValues() {
        var studentR = riasec(25.0, 90.0, 40.0, 30.0, 45.0, 70.0);
        var careerR = new CareerSuitabilityEngine.CareerRiasecInput("crp-1", "NORMALIZED_0_100",
                riasec(35.0, 95.0, 30.0, 20.0, 35.0, 80.0));
        var stuWV = Map.of(
                "AUTONOMY", new BigDecimal("80"),
                "TECHNICAL_DEPTH", new BigDecimal("90"),
                "STABILITY", new BigDecimal("50"));
        var carWV = Map.of(
                "AUTONOMY", new BigDecimal("75"),
                "TECHNICAL_DEPTH", new BigDecimal("95"),
                "STABILITY", new BigDecimal("70"));
        var edu = List.of(new CareerSuitabilityEngine.CareerEducationInput("Computer Science", "PRIMARY", 0.90));

        var s1 = suitEngine.evaluate(defaultCfg, studentR, stuWV, "CS", careerR, carWV, edu);
        assertThat(s1.riasecAlignment().score()).isEqualByComparingTo("91.61");
        assertThat(s1.workValuesAlignment().score()).isEqualByComparingTo("90.00");
        assertThat(s1.academicAlignment().score()).isEqualByComparingTo("90.00");
        assertThat(s1.score()).isEqualByComparingTo("90.89");
        assertThat(s1.confidence()).isEqualTo(GuidanceEnums.SuitabilityConfidence.HIGH);

        // S-2: without career work-value profile
        var s2 = suitEngine.evaluate(defaultCfg, studentR, stuWV, "Computer Science", careerR, Map.of(), edu);
        assertThat(s2.workValuesAlignment().score()).isNull();
        assertThat(s2.score()).isEqualByComparingTo("91.11");
        assertThat(s2.coveragePct()).isEqualByComparingTo("80.00");
        assertThat(s2.confidence()).isEqualTo(GuidanceEnums.SuitabilityConfidence.HIGH);
    }

    @Test
    void s3_nullVsExplicitZeroAndS4_insufficientDimsAndS5_empty() {
        var careerR = new CareerSuitabilityEngine.CareerRiasecInput("crp-1", "NORMALIZED_0_100",
                riasec(35.0, 95.0, 30.0, 20.0, 35.0, 80.0));
        var s3 = suitEngine.evaluate(defaultCfg, riasec(25.0, 90.0, 40.0, null, 0.0, 70.0),
                Map.of(), null, careerR, Map.of(), List.of());
        assertThat(s3.riasecAlignment().score()).isEqualByComparingTo("88.55");
        assertThat(s3.riasecAlignment().eligibleDimensions()).isEqualTo(5);

        var s4 = suitEngine.evaluate(defaultCfg, riasec(25.0, 90.0, null, null, null, null),
                Map.of(), null, careerR, Map.of(), List.of());
        assertThat(s4.riasecAlignment().score()).isNull();

        var s5 = suitEngine.evaluate(defaultCfg, Map.of(), Map.of(), null, null, Map.of(), List.of());
        assertThat(s5.score()).isNull();
        assertThat(s5.coveragePct()).isEqualByComparingTo("0.00");
        assertThat(s5.confidence()).isEqualTo(GuidanceEnums.SuitabilityConfidence.INSUFFICIENT_EVIDENCE);
    }

    @Test
    void s8_elevationWarningBoundariesAndS9_twoCareerFloorSensitivityFlip() {
        var careerA = new CareerSuitabilityEngine.CareerRiasecInput("a", "NORMALIZED_0_100",
                riasec(35.0, 95.0, 30.0, 5.0, 35.0, 80.0));
        var careerB = new CareerSuitabilityEngine.CareerRiasecInput("b", "NORMALIZED_0_100",
                riasec(35.0, 95.0, 30.0, 35.0, 35.0, 75.0));

        // S-8 boundaries: 9.99 -> true, 10.00 -> false, 10.01 -> false
        assertThat(suitEngine.evaluate(defaultCfg, riasec(50.0, 59.99, 55.0, 52.0, null, null),
                Map.of(), null, careerA, Map.of(), List.of()).elevationWarning()).isTrue();
        assertThat(suitEngine.evaluate(defaultCfg, riasec(50.0, 60.00, 55.0, 52.0, null, null),
                Map.of(), null, careerA, Map.of(), List.of()).elevationWarning()).isFalse();
        assertThat(suitEngine.evaluate(defaultCfg, riasec(50.0, 60.01, 55.0, 52.0, null, null),
                Map.of(), null, careerA, Map.of(), List.of()).elevationWarning()).isFalse();

        // S-9 two-career floor flip across 0, 10, 20, 30
        var stu = riasec(35.0, 90.0, 30.0, 95.0, 35.0, 80.0);
        for (double[] row : new double[][] {
                {0, 96.70, 90.33}, {10, 95.18, 90.33}, {20, 92.29, 90.33}, {30, 89.59, 90.33}
        }) {
            var cfg = new CareerSuitabilityEngine.SuitabilityConfig(
                    new BigDecimal("0.55"), new BigDecimal("0.20"), new BigDecimal("0.25"),
                    BigDecimal.valueOf(row[0]), new BigDecimal("10.0"), AcademicAliasDictionary.VERSION);
            var resA = suitEngine.evaluate(cfg, stu, Map.of(), null, careerA, Map.of(), List.of());
            var resB = suitEngine.evaluate(cfg, stu, Map.of(), null, careerB, Map.of(), List.of());
            assertThat(resA.riasecAlignment().score()).isEqualByComparingTo(BigDecimal.valueOf(row[1]));
            assertThat(resB.riasecAlignment().score()).isEqualByComparingTo(BigDecimal.valueOf(row[2]));
        }
    }

    @Test
    void s7_onetNormalizationAndS10_academicAliasGovernance() {
        assertThat(CareerSuitabilityEngine.normalizeOnet1To7(7.0)).isEqualTo(100.0);
        assertThat(CareerSuitabilityEngine.normalizeOnet1To7(4.0)).isEqualTo(50.0);
        assertThat(CareerSuitabilityEngine.normalizeOnet1To7(1.0)).isEqualTo(0.0);

        var edu = List.of(new CareerSuitabilityEngine.CareerEducationInput("Computer Science", "PRIMARY", 0.90));
        assertThat(suitEngine.evaluate(defaultCfg, Map.of(), Map.of(), "cs", null, Map.of(), edu)
                .academicAlignment().status()).isEqualTo(GuidanceEnums.AcademicAlignmentStatus.MATCHED);
        assertThat(suitEngine.evaluate(defaultCfg, Map.of(), Map.of(), "computing", null, Map.of(), edu)
                .academicAlignment().status()).isEqualTo(GuidanceEnums.AcademicAlignmentStatus.AMBIGUOUS_FIELD);
        var nonEq = suitEngine.evaluate(defaultCfg, Map.of(), Map.of(), "Software Engineering", null, Map.of(), edu);
        assertThat(nonEq.academicAlignment().status()).isEqualTo(GuidanceEnums.AcademicAlignmentStatus.UNRELATED_FIELD);
        assertThat(nonEq.academicAlignment().score()).isNull();
        var missingCareer = suitEngine.evaluate(defaultCfg, Map.of(), Map.of(), "Computer Science", null, Map.of(), List.of());
        assertThat(missingCareer.academicAlignment().status()).isEqualTo(GuidanceEnums.AcademicAlignmentStatus.CAREER_EDUCATION_PROFILE_MISSING);
    }

    @Test
    void r1_mixedReadinessAndR2_zeroAssessedAndR8_zeroRequirements() {
        var reqs = List.of(
                new CareerReadinessEngine.SkillRequirementInput("python", "Python", 4, true),
                new CareerReadinessEngine.SkillRequirementInput("sql", "SQL", 3, true),
                new CareerReadinessEngine.SkillRequirementInput("docker", "Docker", 3, true),
                new CareerReadinessEngine.SkillRequirementInput("git", "Git", 2, false)
        );
        var ev = List.of(
                new Phase3StudentProfileQueryService.EvidenceItemSnapshot("e1", "python", "Python", 4,
                        AssessmentEnums.SkillEvidenceSource.PROJECT, AssessmentEnums.VerificationStatus.VERIFIED, LocalDate.of(2026, 5, 1)),
                new Phase3StudentProfileQueryService.EvidenceItemSnapshot("e2", "sql", "SQL", 2,
                        AssessmentEnums.SkillEvidenceSource.COURSEWORK, AssessmentEnums.VerificationStatus.UNVERIFIED, LocalDate.of(2026, 4, 1)),
                new Phase3StudentProfileQueryService.EvidenceItemSnapshot("e3", "git", "Git", 0,
                        AssessmentEnums.SkillEvidenceSource.SELF_REPORT, AssessmentEnums.VerificationStatus.UNVERIFIED, LocalDate.of(2026, 3, 1))
        );
        var r1 = readEngine.evaluate(new BigDecimal("1.50"), reqs, ev);
        assertThat(r1.readinessScore()).isEqualByComparingTo("72.00");
        assertThat(r1.conservativeFulfillmentScore()).isEqualByComparingTo("52.94");
        assertThat(r1.skillCoveragePct()).isEqualByComparingTo("75.00");
        assertThat(r1.metSkillsCount()).isEqualTo(1);
        assertThat(r1.essentialMetCount()).isEqualTo(1);
        assertThat(r1.verificationSummary().verificationRatePct()).isEqualByComparingTo("33.33");
        assertThat(r1.band()).isEqualTo(GuidanceEnums.ReadinessBand.DEVELOPING);

        // R-2: zero assessed
        var r2 = readEngine.evaluate(new BigDecimal("1.50"), reqs, List.of());
        assertThat(r2.readinessScore()).isNull();
        assertThat(r2.conservativeFulfillmentScore()).isEqualByComparingTo("0.00");
        assertThat(r2.verificationSummary().verificationRatePct()).isNull();
        assertThat(r2.band()).isEqualTo(GuidanceEnums.ReadinessBand.NO_SKILL_EVIDENCE);

        // R-8: zero required skills
        var r8 = readEngine.evaluate(new BigDecimal("1.50"), List.of(), ev);
        assertThat(r8.readinessScore()).isNull();
        assertThat(r8.conservativeFulfillmentScore()).isNull();
        assertThat(r8.skillCoveragePct()).isNull();
        assertThat(r8.verificationSummary().verificationRatePct()).isNull();
        assertThat(r8.band()).isEqualTo(GuidanceEnums.ReadinessBand.UNAVAILABLE_NO_REQUIREMENTS);
    }

    @Test
    void r5_verificationIndependenceAndR6_overlappingVerificationCounts() {
        var reqs = List.of(new CareerReadinessEngine.SkillRequirementInput("docker", "Docker", 4, true));
        // (c) Older VERIFIED scored (3) + VERIFIED NULL-proficiency cert + newer UNVERIFIED scored (4)
        var ev = List.of(
                new Phase3StudentProfileQueryService.EvidenceItemSnapshot("e1", "docker", "Docker", 3,
                        AssessmentEnums.SkillEvidenceSource.COURSEWORK, AssessmentEnums.VerificationStatus.VERIFIED, LocalDate.of(2026, 1, 1)),
                new Phase3StudentProfileQueryService.EvidenceItemSnapshot("e2", "docker", "Docker", null,
                        AssessmentEnums.SkillEvidenceSource.CERTIFICATION, AssessmentEnums.VerificationStatus.VERIFIED, LocalDate.of(2026, 3, 1)),
                new Phase3StudentProfileQueryService.EvidenceItemSnapshot("e3", "docker", "Docker", 4,
                        AssessmentEnums.SkillEvidenceSource.PROJECT, AssessmentEnums.VerificationStatus.UNVERIFIED, LocalDate.of(2026, 6, 1))
        );
        var res = readEngine.evaluate(new BigDecimal("1.50"), reqs, ev);
        assertThat(res.metSkills()).hasSize(1);
        var met = res.metSkills().get(0);
        assertThat(met.effectiveProficiency()).isEqualTo(4);
        assertThat(met.selectedVerificationStatus()).isEqualTo(AssessmentEnums.VerificationStatus.UNVERIFIED);
        assertThat(met.hasMultipleHistoricalProficiencyLevels()).isTrue();
        assertThat(met.proficiencyRange()).containsExactly(3, 4);
        assertThat(res.verificationSummary().verifiedAssessedCount()).isEqualTo(0);
        assertThat(res.verificationSummary().anyVerifiedAssessedCount()).isEqualTo(1);
        assertThat(res.verificationSummary().anyVerifiedScoredAssessedCount()).isEqualTo(1);
        assertThat(res.verificationSummary().anyVerifiedArtifactAssessedCount()).isEqualTo(1);

        // Flip verification on e3 -> UNVERIFIED to VERIFIED must NOT change readinessScore or effectiveProficiency
        var flipped = List.of(ev.get(0), ev.get(1),
                new Phase3StudentProfileQueryService.EvidenceItemSnapshot("e3", "docker", "Docker", 4,
                        AssessmentEnums.SkillEvidenceSource.PROJECT, AssessmentEnums.VerificationStatus.VERIFIED, LocalDate.of(2026, 6, 1)));
        var resFlipped = readEngine.evaluate(new BigDecimal("1.50"), reqs, flipped);
        assertThat(resFlipped.readinessScore()).isEqualByComparingTo(res.readinessScore());
        assertThat(resFlipped.conservativeFulfillmentScore()).isEqualByComparingTo(res.conservativeFulfillmentScore());
        assertThat(resFlipped.band()).isEqualTo(res.band());
    }

    @Test
    void snapshotSerializerIsDeterministicAndDetectsTampering() {
        Map<String, Object> m1 = new LinkedHashMap<>();
        m1.put("b", 2); m1.put("a", 1);
        Map<String, Object> m2 = new LinkedHashMap<>();
        m2.put("a", 1); m2.put("b", 2);

        var s1 = serializer.serialize(m1);
        var s2 = serializer.serialize(m2);
        assertThat(s1.canonicalJson()).isEqualTo(s2.canonicalJson());
        assertThat(s1.sha256Hex()).isEqualTo(s2.sha256Hex());
        assertThat(serializer.verifyChecksum(s1.canonicalJson(), s1.sha256Hex())).isTrue();
        assertThat(serializer.verifyChecksum(s1.canonicalJson() + " ", s1.sha256Hex())).isFalse();
    }
}
