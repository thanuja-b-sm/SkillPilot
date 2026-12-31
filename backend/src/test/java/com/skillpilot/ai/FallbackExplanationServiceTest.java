package com.skillpilot.ai;

import com.skillpilot.dto.ai.SkillGapExplanationContext;
import com.skillpilot.service.ai.FallbackExplanationService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FallbackExplanationServiceTest {

    private final FallbackExplanationService service = new FallbackExplanationService();

    @Test
    void nullCurrentLevelRendersAsUnassessedNeverLevelNull() {
        var ctx = SkillGapExplanationContext.builder()
                .targetCareerTitle("Data Analyst")
                .skillId("bigquery")
                .skillName("BigQuery")
                .requiredLevel(3)
                .currentLevel(null)
                .status("UNASSESSED")
                .priority(1)
                .essentiality("ESSENTIAL")
                .prerequisites(List.of())
                .evidenceSource("UNASSESSED")
                .build();

        var resp = service.getSkillGapStructuredFallback(ctx);
        assertThat(resp.getSummary()).contains("Unassessed");
        assertThat(resp.getSummary()).doesNotContain("Level null");
        assertThat(resp.getSummary()).doesNotContain("Level 0");
        assertThat(resp.getGroundedFacts()).contains("Current: Unassessed");
    }

    @Test
    void explicitZeroCurrentLevelRemainsLevelZero() {
        var ctx = SkillGapExplanationContext.builder()
                .targetCareerTitle("Data Analyst")
                .skillName("SQL")
                .requiredLevel(3)
                .currentLevel(0)
                .status("BELOW_REQUIRED")
                .priority(1)
                .essentiality("ESSENTIAL")
                .prerequisites(List.of())
                .evidenceSource("SELF_ASSESSMENT")
                .build();

        var resp = service.getSkillGapStructuredFallback(ctx);
        assertThat(resp.getSummary()).contains("Level 0");
        assertThat(resp.getSummary()).doesNotContain("Unassessed");
    }

    @Test
    void positiveCurrentLevelAndMissingRequiredLevelHandledCleanly() {
        var ctx = SkillGapExplanationContext.builder()
                .targetCareerTitle("Cloud Engineer")
                .skillName("Docker")
                .requiredLevel(null)
                .currentLevel(2)
                .status("DEVELOPING")
                .priority(null)
                .essentiality("RECOMMENDED")
                .prerequisites(List.of("Linux"))
                .evidenceSource("PROJECT")
                .build();

        var resp = service.getSkillGapStructuredFallback(ctx);
        assertThat(resp.getSummary()).contains("Level 2");
        assertThat(resp.getSummary()).contains("Unavailable");
        assertThat(resp.getSummary()).contains("Unspecified");
    }
}
