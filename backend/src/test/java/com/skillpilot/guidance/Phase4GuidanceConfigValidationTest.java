package com.skillpilot.guidance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.config.RoadmapProperties;
import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.entity.guidance.GuidanceEnums;
import com.skillpilot.entity.guidance.Phase4ScoringConfiguration;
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
import com.skillpilot.service.guidance.AcademicAliasDictionary;
import com.skillpilot.service.guidance.CanonicalSnapshotSerializer;
import com.skillpilot.service.guidance.CareerReadinessEngine;
import com.skillpilot.service.guidance.CareerSuitabilityEngine;
import com.skillpilot.service.guidance.Phase4GuidanceEvaluationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class Phase4GuidanceConfigValidationTest {

    @Mock private UserRepository userRepo;
    @Mock private UserTargetCareerRepository userTargetCareerRepo;
    @Mock private CareerRepository careerRepo;
    @Mock private CareerEducationProfileRepository educationProfileRepo;
    @Mock private CareerRiasecProfileRepository careerRiasecRepo;
    @Mock private OkbCareerPublicationRepository okbPublicationRepo;
    @Mock private CareerWorkValueProfileRepository workValueRepo;
    @Mock private StudentInterestProfileRepository interestProfileRepo;
    @Mock private Phase4ScoringConfigurationRepository configRepo;
    @Mock private Phase4GuidanceEvaluationRepository evaluationRepo;
    @Mock private Phase3StudentProfileQueryService phase3QueryService;

    private Phase4GuidanceEvaluationService service;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper();
        service = new Phase4GuidanceEvaluationService(
                userRepo, userTargetCareerRepo, careerRepo, educationProfileRepo,
                careerRiasecRepo, okbPublicationRepo, workValueRepo, interestProfileRepo,
                configRepo, evaluationRepo, phase3QueryService,
                new CareerSuitabilityEngine(new AcademicAliasDictionary()),
                new CareerReadinessEngine(),
                new CanonicalSnapshotSerializer(mapper),
                mapper
        );
    }

    @Test
    void publishRejectsNonStrictWeightSum() {
        assertThatThrownBy(() -> service.publishNewConfig(
                "phase4-v1.1",
                new BigDecimal("0.550"),
                new BigDecimal("0.200"),
                new BigDecimal("0.249"), // sums to 0.999 -> must be rejected
                new BigDecimal("20.00"),
                new BigDecimal("10.00"),
                new BigDecimal("1.50"),
                "Test strict sum",
                "admin-1"
        )).isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("1.000");
    }

    @Test
    void publishRejectsNegativeWeightsAndOutOfRangeThresholds() {
        assertThatThrownBy(() -> service.publishNewConfig(
                "phase4-v1.1",
                new BigDecimal("-0.100"),
                new BigDecimal("0.600"),
                new BigDecimal("0.500"),
                new BigDecimal("20.00"),
                new BigDecimal("10.00"),
                new BigDecimal("1.50"),
                "Negative weight",
                "admin-1"
        )).isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("riasecWeight");

        assertThatThrownBy(() -> service.publishNewConfig(
                "phase4-v1.1",
                new BigDecimal("0.550"),
                new BigDecimal("0.200"),
                new BigDecimal("0.250"),
                new BigDecimal("20.00"),
                new BigDecimal("10.00"),
                new BigDecimal("0.50"), // below 1.00
                "Invalid multiplier",
                "admin-1"
        )).isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("essentialSkillMultiplier");

        assertThatThrownBy(() -> service.publishNewConfig(
                "phase4-v1.1",
                new BigDecimal("0.550"),
                new BigDecimal("0.200"),
                new BigDecimal("0.250"),
                new BigDecimal("105.00"), // above 100.00
                new BigDecimal("10.00"),
                new BigDecimal("1.50"),
                "Invalid floor",
                "admin-1"
        )).isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("riasecWeightFloor");
    }

    @Test
    void publishValidConfigSupersedesPreviousActiveConfig() {
        Phase4ScoringConfiguration prev = Phase4ScoringConfiguration.builder()
                .id("p4cfg-old")
                .configVersion("phase4-v1.0")
                .status(GuidanceEnums.ConfigStatus.ACTIVE)
                .isActive(true)
                .build();

        when(configRepo.findByConfigVersion("phase4-v1.1")).thenReturn(Optional.empty());
        when(configRepo.findFirstByIsActiveTrue()).thenReturn(Optional.of(prev));
        when(configRepo.saveAndFlush(any(Phase4ScoringConfiguration.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        Phase4ScoringConfiguration created = service.publishNewConfig(
                "phase4-v1.1",
                new BigDecimal("0.500"),
                new BigDecimal("0.200"),
                new BigDecimal("0.300"),
                new BigDecimal("25.00"),
                new BigDecimal("12.00"),
                new BigDecimal("2.00"),
                "Rebalance academic weight",
                "admin-1"
        );

        assertThat(prev.getIsActive()).isFalse();
        assertThat(prev.getStatus()).isEqualTo(GuidanceEnums.ConfigStatus.SUPERSEDED);
        assertThat(created.getConfigVersion()).isEqualTo("phase4-v1.1");
        assertThat(created.getIsActive()).isTrue();
        assertThat(created.getStatus()).isEqualTo(GuidanceEnums.ConfigStatus.ACTIVE);
        verify(configRepo).saveAndFlush(prev);
    }

    @Test
    void getActiveConfigThrowsWhenMissing() {
        when(configRepo.findFirstByIsActiveTrue()).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getActiveConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No active Phase 4 scoring configuration");
    }

    @Test
    void runtimeSummaryReflectsRealDatabaseAndRoadmapProperties() {
        Phase4ScoringConfiguration active = Phase4ScoringConfiguration.builder()
                .configVersion("phase4-v1.0")
                .suitabilityVersion("suitability-v1")
                .readinessVersion("readiness-v1")
                .academicAliasVersion("academic-aliases-v1.0")
                .isActive(true)
                .build();
        when(configRepo.findFirstByIsActiveTrue()).thenReturn(Optional.of(active));
        when(careerRepo.countByIsActiveTrue()).thenReturn(28L);
        when(careerRepo.findByIsActiveTrue()).thenReturn(List.of());
        when(workValueRepo.findAll()).thenReturn(List.of());

        RoadmapProperties props = new RoadmapProperties();
        props.setCapacityBufferRatio(new BigDecimal("0.80"));

        var summary = service.getRuntimeSummary(props);
        assertThat(summary.activeConfigVersion()).isEqualTo("phase4-v1.0");
        assertThat(summary.activeCareerCount()).isEqualTo(28L);
        assertThat(summary.approvedWorkValueRowCount()).isZero();
        assertThat(summary.roadmapCapacityBufferRatio()).isEqualByComparingTo("0.80");
    }

    @Test
    void changingEssentialMultiplierChangesReadinessScore() {
        CareerReadinessEngine engine = new CareerReadinessEngine();
        var reqs = List.of(
                new CareerReadinessEngine.SkillRequirementInput("java", "Java", 4, true),
                new CareerReadinessEngine.SkillRequirementInput("git", "Git", 4, false)
        );
        var ev = List.of(
                new Phase3StudentProfileQueryService.EvidenceItemSnapshot(
                        "e1", "java", "Java", 2, AssessmentEnums.SkillEvidenceSource.SELF_REPORT,
                        AssessmentEnums.VerificationStatus.UNVERIFIED, LocalDate.of(2026, 10, 1)),
                new Phase3StudentProfileQueryService.EvidenceItemSnapshot(
                        "e2", "git", "Git", 4, AssessmentEnums.SkillEvidenceSource.SELF_REPORT,
                        AssessmentEnums.VerificationStatus.UNVERIFIED, LocalDate.of(2026, 10, 1))
        );

        var r1 = engine.evaluate(new BigDecimal("1.00"), reqs, ev);
        var r2 = engine.evaluate(new BigDecimal("3.00"), reqs, ev);

        assertThat(r2.readinessScore()).isLessThan(r1.readinessScore());
    }

    @Test
    void roadmapPropertiesValidatesCapacityBufferRatio() {
        RoadmapProperties props = new RoadmapProperties();
        assertThat(props.resolveValidatedBufferRatio(null)).isEqualByComparingTo("0.85");
        assertThat(props.resolveValidatedBufferRatio(new BigDecimal("0.75"))).isEqualByComparingTo("0.75");
        assertThatThrownBy(() -> props.resolveValidatedBufferRatio(new BigDecimal("0.49")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> props.resolveValidatedBufferRatio(new BigDecimal("1.01")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
