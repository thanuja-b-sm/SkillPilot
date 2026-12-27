package com.skillpilot;

import com.skillpilot.dto.response.*;
import com.skillpilot.entity.*;
import com.skillpilot.repository.SkillPrerequisiteRepository;
import com.skillpilot.service.CareerMapper;
import com.skillpilot.service.SkillGapAnalysisEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SkillGapAnalysisEngineTest {

    @Mock
    private SkillPrerequisiteRepository prerequisiteRepository;

    private SkillGapAnalysisEngine engine;
    private SkillGapAnalysisEngine engineWithPrereqs;

    @BeforeEach
    void setUp() {
        engine = new SkillGapAnalysisEngine(new CareerMapper());
        engineWithPrereqs = new SkillGapAnalysisEngine(new CareerMapper(), prerequisiteRepository);
    }

    private Skill createSkill(String id, String name, String categoryName) {
        SkillCategory category = SkillCategory.builder().id("cat-" + id).name(categoryName).build();
        return Skill.builder()
                .id(id)
                .name(name)
                .category(categoryName)
                .skillCategory(category)
                .build();
    }

    @Test
    void test1_targetCareerWithAllSkillsAtBenchmark() {
        Skill py = createSkill("py", "Python", "Programming");
        Skill sql = createSkill("sql", "SQL", "Data");
        Career career = Career.builder()
                .id("c1").title("Data Engineer")
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(py).requiredLevel(4).isEssential(true).build(),
                        CareerSkillRequirement.builder().id("r2").skill(sql).requiredLevel(3).isEssential(false).build()
                ))
                .build();

        SkillGapAnalysisResponse result = engine.analyze(career, Map.of("py", 4, "sql", 3));
        assertThat(result.getReadinessScore()).isEqualTo(100);
        assertThat(result.getSummary().getAtBenchmark()).isEqualTo(2);
        assertThat(result.getSummary().getDemonstratedReadinessScore()).isEqualTo(100);
        assertThat(result.getSummary().getEvidenceCoverage()).isEqualTo(100);
        assertThat(result.getPriorities()).isEmpty();
        assertThat(result.getFocusFirst()).isEmpty();
        assertThat(result.getRequirements().get(0).getStatus()).isEqualTo("AT_BENCHMARK");
        assertThat(result.getRequirements().get(0).getGap()).isEqualTo(0);
        assertThat(result.getRequirements().get(0).getGapPercentage()).isEqualTo(0.0);
    }

    @Test
    void test2_targetCareerWithPartialSkillReadiness() {
        Skill py = createSkill("py", "Python", "Programming");
        Career career = Career.builder()
                .id("c1").title("Developer")
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(py).requiredLevel(4).isEssential(false).build()
                ))
                .build();

        // 2 out of 4 -> 50%
        SkillGapAnalysisResponse result = engine.analyze(career, Map.of("py", 2));
        assertThat(result.getReadinessScore()).isEqualTo(50);
        assertThat(result.getSummary().getDemonstratedReadinessScore()).isEqualTo(50);
        assertThat(result.getSummary().getEvidenceCoverage()).isEqualTo(100);
        assertThat(result.getRequirements().get(0).getStatus()).isEqualTo("SIGNIFICANT_GAP");
        assertThat(result.getRequirements().get(0).getGap()).isEqualTo(2);
        assertThat(result.getRequirements().get(0).getGapPercentage()).isEqualTo(50.0);
    }

    @Test
    void test3_targetCareerWithExplicitLevelZero() {
        Skill py = createSkill("py", "Python", "Programming");
        Career career = Career.builder()
                .id("c1").title("Developer")
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(py).requiredLevel(3).isEssential(true).build()
                ))
                .build();

        SkillGapAnalysisResponse zeroRes = engine.analyze(career, Map.of("py", 0));
        SkillRequirementGapResponse zeroItem = zeroRes.getRequirements().get(0);
        assertThat(zeroItem.getCurrentLevel()).isEqualTo(0);
        assertThat(zeroItem.getStatus()).isEqualTo("SIGNIFICANT_GAP");
        assertThat(zeroItem.getEvidenceState()).isEqualTo("ASSESSED_LEVEL_0");
        assertThat(zeroItem.getGap()).isEqualTo(3);
        assertThat(zeroItem.getGapPercentage()).isEqualTo(100.0);
        assertThat(zeroRes.getSummary().getAssessedRequirements()).isEqualTo(1);
        assertThat(zeroRes.getSummary().getUnassessedRequirements()).isEqualTo(0);
        assertThat(zeroRes.getSummary().getEvidenceCoverage()).isEqualTo(100);
        assertThat(zeroRes.getSummary().getDemonstratedReadinessScore()).isEqualTo(0);
    }

    @Test
    void test4_targetCareerWithUnassessedSkills() {
        Skill py = createSkill("py", "Python", "Programming");
        Career career = Career.builder()
                .id("c1").title("Developer")
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(py).requiredLevel(4).isEssential(true).build()
                ))
                .build();

        SkillGapAnalysisResponse result = engine.analyze(career, Map.of());
        assertThat(result.getReadinessScore()).isEqualTo(0);
        assertThat(result.getSummary().getDemonstratedReadinessScore()).isEqualTo(0);
        assertThat(result.getSummary().getEvidenceCoverage()).isEqualTo(0);
        assertThat(result.getSummary().getUnassessedRequirements()).isEqualTo(1);
        SkillRequirementGapResponse req = result.getRequirements().get(0);
        assertThat(req.getStatus()).isEqualTo("UNASSESSED");
        assertThat(req.getCurrentLevel()).isNull();
        // UNKNOWN IS NOT ZERO: gap is null
        assertThat(req.getGap()).isNull();
        assertThat(req.getGapPercentage()).isNull();
        // Backward compatibility helper returns 0
        assertThat(req.getGapAmount()).isEqualTo(0);
        assertThat(req.getNextAction()).contains("Complete skill self-assessment");
    }

    @Test
    void test5_overBenchmarkSkillCapsAtFullAttainment() {
        Skill py = createSkill("py", "Python", "Programming");
        Career career = Career.builder()
                .id("c1").title("Developer")
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(py).requiredLevel(3).isEssential(true).build()
                ))
                .build();

        // Level 5 out of 3 -> caps at 100%, does not inflate to 167%
        SkillGapAnalysisResponse result = engine.analyze(career, Map.of("py", 5));
        assertThat(result.getReadinessScore()).isEqualTo(100);
        assertThat(result.getRequirements().get(0).getStatus()).isEqualTo("AT_BENCHMARK");
        assertThat(result.getRequirements().get(0).getGap()).isEqualTo(0);
        assertThat(result.getRequirements().get(0).getGapPercentage()).isEqualTo(0.0);
    }

    @Test
    void test6_essentialGapOutranksLargerSupportingGap() {
        Skill essentialSkill = createSkill("sd", "System Design", "Architecture");
        Skill nonEssentialSkill = createSkill("docker", "Docker", "DevOps");

        Career career = Career.builder()
                .id("c1").title("Backend Engineer")
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(essentialSkill).requiredLevel(4).isEssential(true).build(),
                        CareerSkillRequirement.builder().id("r2").skill(nonEssentialSkill).requiredLevel(4).isEssential(false).build()
                ))
                .build();

        // Essential skill has gap 2 (level 2 of 4) -> priority CRITICAL
        // Supporting skill has gap 4 (level 0 of 4) -> priority HIGH (gap >= 3, supporting)
        SkillGapAnalysisResponse result = engine.analyze(career, Map.of("sd", 2, "docker", 0));

        List<SkillRequirementGapResponse> priorities = result.getPriorities();
        assertThat(priorities).hasSize(2);
        assertThat(priorities.get(0).getSkillId()).isEqualTo("sd");
        assertThat(priorities.get(0).getPriority()).isEqualTo("CRITICAL");
        assertThat(priorities.get(1).getSkillId()).isEqualTo("docker");
        assertThat(priorities.get(1).getPriority()).isEqualTo("HIGH");
    }

    @Test
    void test7_equalPrioritiesAreDeterministic() {
        Skill s1 = createSkill("s1", "Alpha", "General");
        Skill s2 = createSkill("s2", "Beta", "General");
        Career career = Career.builder()
                .id("c1").title("Tech Lead")
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(s1).requiredLevel(4).isEssential(true).build(),
                        CareerSkillRequirement.builder().id("r2").skill(s2).requiredLevel(4).isEssential(true).build()
                ))
                .build();

        SkillGapAnalysisResponse r1 = engine.analyze(career, Map.of("s1", 2, "s2", 2));
        SkillGapAnalysisResponse r2 = engine.analyze(career, Map.of("s1", 2, "s2", 2));

        assertThat(r1.getPriorities().get(0).getSkillName()).isEqualTo("Alpha");
        assertThat(r1.getPriorities().get(1).getSkillName()).isEqualTo("Beta");
        assertThat(r2.getPriorities().get(0).getSkillName()).isEqualTo("Alpha");
    }

    @Test
    void test8_dependencyPrerequisiteOutranksDownstreamSkill() {
        Skill python = createSkill("py", "Python", "Programming");
        Skill ml = createSkill("ml", "Machine Learning", "Data & Analytics");

        Career career = Career.builder()
                .id("c1").title("ML Engineer")
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(python).requiredLevel(4).isEssential(true).build(),
                        CareerSkillRequirement.builder().id("r2").skill(ml).requiredLevel(4).isEssential(true).build()
                ))
                .build();

        // Setup prerequisite: ML requires Python
        SkillPrerequisite prereq = SkillPrerequisite.builder()
                .id("p1")
                .skill(ml)
                .prerequisiteSkill(python)
                .priorityOrder(1)
                .isActive(true)
                .build();

        when(prerequisiteRepository.findByIsActiveTrueOrderByPriorityOrderAsc()).thenReturn(List.of(prereq));

        // Both skills have gap 2 (level 2 of 4)
        SkillGapAnalysisResponse result = engineWithPrereqs.analyze(career, Map.of("py", 2, "ml", 2));

        SkillRequirementGapResponse pyResp = result.getRequirements().stream()
                .filter(r -> r.getSkillId().equals("py")).findFirst().orElseThrow();
        SkillRequirementGapResponse mlResp = result.getRequirements().stream()
                .filter(r -> r.getSkillId().equals("ml")).findFirst().orElseThrow();

        assertThat(pyResp.getDependencyStatus()).isEqualTo("BLOCKS_OTHER_REQUIREMENTS");
        assertThat(pyResp.getUnblockedSkills()).contains("Machine Learning");
        assertThat(mlResp.getDependencyStatus()).isEqualTo("BLOCKED_BY_PREREQUISITES");
        assertThat(mlResp.getMissingPrerequisites()).contains("Python");

        // In Focus First, Python must appear before Machine Learning due to dependency ordering
        assertThat(result.getFocusFirst()).isNotEmpty();
        assertThat(result.getFocusFirst().get(0).getSkillId()).isEqualTo("py");
        assertThat(result.getFocusFirst().get(0).getDependencyStatus()).isEqualTo("BLOCKS_OTHER_REQUIREMENTS");
        assertThat(result.getFocusFirst().get(0).getFocusReason()).contains("unlocks downstream requirement(s)");
    }

    @Test
    void test9_noDependencyExistsWhenMappingIsAbsent() {
        Skill s1 = createSkill("s1", "Skill A", "General");
        Skill s2 = createSkill("s2", "Skill B", "General");
        Career career = Career.builder()
                .id("c1").title("Role")
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(s1).requiredLevel(3).isEssential(true).build(),
                        CareerSkillRequirement.builder().id("r2").skill(s2).requiredLevel(3).isEssential(true).build()
                ))
                .build();

        SkillGapAnalysisResponse result = engine.analyze(career, Map.of("s1", 1, "s2", 1));
        for (SkillRequirementGapResponse req : result.getRequirements()) {
            assertThat(req.getDependencyStatus()).isEqualTo("INDEPENDENT");
            assertThat(req.getUnblockedSkills()).isEmpty();
            assertThat(req.getMissingPrerequisites()).isEmpty();
        }
    }

    @Test
    void test10_skillEvidenceSourceAndConfidencePreserved() {
        Skill py = createSkill("py", "Python", "Programming");
        Career career = Career.builder()
                .id("c1").title("Developer")
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(py).requiredLevel(4).isEssential(true).build()
                ))
                .build();

        LocalDateTime now = LocalDateTime.now();
        UserSkill userSkill = UserSkill.builder()
                .skill(py)
                .level(3)
                .source(EvidenceSource.IMPORTED)
                .confidence(EvidenceConfidence.HIGH)
                .updatedAt(now)
                .build();

        SkillGapAnalysisResponse result = engine.analyze(career, List.of(userSkill));
        SkillRequirementGapResponse req = result.getRequirements().get(0);

        assertThat(req.getEvidenceSource()).isEqualTo("IMPORTED");
        assertThat(req.getEvidenceConfidence()).isEqualTo("HIGH");
        assertThat(req.getLastUpdated()).isEqualTo(now);
    }

    @Test
    void test11_demonstratedReadinessVsEvidenceCoverage() {
        Skill py = createSkill("py", "Python", "Programming");
        Skill sql = createSkill("sql", "SQL", "Data");
        Skill aws = createSkill("aws", "AWS", "Cloud");
        Career career = Career.builder()
                .id("c1").title("Cloud Data Engineer")
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(py).requiredLevel(4).isEssential(true).build(),
                        CareerSkillRequirement.builder().id("r2").skill(sql).requiredLevel(4).isEssential(true).build(),
                        CareerSkillRequirement.builder().id("r3").skill(aws).requiredLevel(4).isEssential(true).build()
                ))
                .build();

        // 2 skills assessed at benchmark (4/4), 1 unassessed
        SkillGapAnalysisResponse result = engine.analyze(career, Map.of("py", 4, "sql", 4));

        // Demonstrated readiness across assessed is 100%
        assertThat(result.getSummary().getDemonstratedReadinessScore()).isEqualTo(100);
        // Evidence coverage is 2/3 = 67%
        assertThat(result.getSummary().getEvidenceCoverage()).isEqualTo(67);
        // Overall readiness across whole career is 2/3 = 67%
        assertThat(result.getSummary().getOverallReadinessScore()).isEqualTo(67);
        assertThat(result.getReadinessScore()).isEqualTo(67);
    }

    @Test
    void test12_scoreBoundedZeroToHundredAndNoDivisionByZero() {
        Skill s1 = createSkill("s1", "Skill 1", "General");
        Career career = Career.builder()
                .id("c1").title("Test")
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(s1).requiredLevel(3).isEssential(true).build()
                ))
                .build();

        assertThat(engine.analyze(career, Map.of()).getReadinessScore()).isEqualTo(0);
        assertThat(engine.analyze(career, Map.of("s1", 10)).getReadinessScore()).isEqualTo(100);

        Career empty = Career.builder().id("c0").title("Empty").requiredSkills(List.of()).build();
        SkillGapAnalysisResponse emptyRes = engine.analyze(empty, Map.of());
        assertThat(emptyRes.getReadinessScore()).isEqualTo(0);
        assertThat(emptyRes.getSummary().getEvidenceCoverage()).isEqualTo(0);
        assertThat(emptyRes.getRequirements()).isEmpty();
    }

    @Test
    void test13_categoryDiagnosticsGeneratedCorrectly() {
        Skill py = createSkill("py", "Python", "Programming");
        Skill js = createSkill("js", "JavaScript", "Programming");
        Skill sql = createSkill("sql", "SQL", "Data & Analytics");

        Career career = Career.builder()
                .id("c1").title("Full Stack")
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(py).requiredLevel(4).isEssential(true).build(),
                        CareerSkillRequirement.builder().id("r2").skill(js).requiredLevel(4).isEssential(false).build(),
                        CareerSkillRequirement.builder().id("r3").skill(sql).requiredLevel(4).isEssential(true).build()
                ))
                .build();

        SkillGapAnalysisResponse result = engine.analyze(career, Map.of("py", 4, "js", 2));
        List<CategoryDiagnosticResponse> catDiags = result.getCategoryDiagnostics();

        assertThat(catDiags).hasSize(2);
        // Ordered by category name: Data & Analytics, then Programming
        assertThat(catDiags.get(0).getCategoryName()).isEqualTo("Data & Analytics");
        assertThat(catDiags.get(0).getUnassessedCount()).isEqualTo(1);
        assertThat(catDiags.get(0).getCategoryReadiness()).isEqualTo(0);

        assertThat(catDiags.get(1).getCategoryName()).isEqualTo("Programming");
        assertThat(catDiags.get(1).getTotalRequirements()).isEqualTo(2);
        assertThat(catDiags.get(1).getAtBenchmarkCount()).isEqualTo(1);
        assertThat(catDiags.get(1).getGapCount()).isEqualTo(1);
        assertThat(catDiags.get(1).getAssessedCount()).isEqualTo(2);
        // Programming: py weight 2.0 (100%), js weight 1.0 (50%) -> (2.0 + 0.5) / 3.0 = 83%
        assertThat(catDiags.get(1).getCategoryReadiness()).isEqualTo(83);
    }

    @Test
    void test14_focusFirstProvidesDeterministicTopRecommendations() {
        Skill s1 = createSkill("s1", "Alpha", "General");
        Skill s2 = createSkill("s2", "Beta", "General");
        Skill s3 = createSkill("s3", "Gamma", "General");
        Career career = Career.builder()
                .id("c1").title("Role")
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(s1).requiredLevel(4).isEssential(true).build(),
                        CareerSkillRequirement.builder().id("r2").skill(s2).requiredLevel(4).isEssential(false).build(),
                        CareerSkillRequirement.builder().id("r3").skill(s3).requiredLevel(4).isEssential(true).build()
                ))
                .build();

        // s1: gap 3 (essential) -> CRITICAL
        // s2: gap 3 (supporting) -> HIGH
        // s3: unassessed (essential) -> CRITICAL
        SkillGapAnalysisResponse result = engine.analyze(career, Map.of("s1", 1, "s2", 1));

        List<FocusFirstItemResponse> focusFirst = result.getFocusFirst();
        assertThat(focusFirst).isNotEmpty();
        // s1 (assessed essential) comes before s3 (unassessed essential)
        assertThat(focusFirst.get(0).getSkillId()).isEqualTo("s1");
        assertThat(focusFirst.get(0).getPriority()).isEqualTo("CRITICAL");
        assertThat(focusFirst.get(1).getSkillId()).isEqualTo("s3");
        assertThat(focusFirst.get(1).getPriority()).isEqualTo("CRITICAL");
        assertThat(focusFirst.get(2).getSkillId()).isEqualTo("s2");
        assertThat(focusFirst.get(2).getPriority()).isEqualTo("HIGH");
    }
}
