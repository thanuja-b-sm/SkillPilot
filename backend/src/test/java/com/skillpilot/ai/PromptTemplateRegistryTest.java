package com.skillpilot.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.ai.*;
import com.skillpilot.service.ai.PromptTemplateRegistry;
import com.skillpilot.service.ai.provider.AiPrompt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PromptTemplateRegistryTest {

    private PromptTemplateRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new PromptTemplateRegistry(new ObjectMapper());
    }

    @Test
    @DisplayName("Registry provides all six supported prompt versions")
    void supportedVersions() {
        List<String> versions = registry.getSupportedVersions();
        assertThat(versions).containsExactlyInAnyOrder(
                "career-explanation-v1",
                "skill-gap-explanation-v1",
                "roadmap-explanation-v1",
                "market-explanation-v1",
                "resource-guidance-v1",
                "career-assistant-v1"
        );
    }

    @Test
    @DisplayName("Career explanation prompt enforces system instructions and versioning")
    void careerExplanationPrompt() {
        CareerExplanationContext ctx = CareerExplanationContext.builder()
                .careerId("data-analyst")
                .careerTitle("Data Analyst")
                .fitScore(85)
                .fitLabel("STRONG_FIT")
                .confidence("HIGH")
                .dimensionScores(Map.of("skills", 80, "interests", 90))
                .strengths(List.of("SQL", "Python"))
                .limitingEvidence(List.of("AWS"))
                .build();

        AiPrompt prompt = registry.buildCareerExplanationPrompt(ctx);
        assertThat(prompt.getPromptVersion()).isEqualTo(PromptTemplateRegistry.VERSION_CAREER_EXPLANATION);
        assertThat(prompt.getContextType()).isEqualTo("CAREER_EXPLANATION");
        assertThat(prompt.getSystemInstruction()).contains("grounded AI explanation");
        assertThat(prompt.getSystemInstruction()).contains("NO EMPLOYMENT GUARANTEES");
        assertThat(prompt.getUserPrompt()).contains("Data Analyst");
        assertThat(prompt.getUserPrompt()).contains("85%");
    }

    @Test
    @DisplayName("Skill gap explanation prompt includes diagnostic context")
    void skillGapExplanationPrompt() {
        SkillGapExplanationContext ctx = SkillGapExplanationContext.builder()
                .targetCareerTitle("Cloud Engineer")
                .skillId("aws-arch")
                .skillName("AWS Cloud Architecture")
                .requiredLevel(4)
                .currentLevel(1)
                .status("DEVELOPING")
                .priority(1)
                .essentiality("ESSENTIAL")
                .prerequisites(List.of("Networking Basics"))
                .evidenceSource("ASSESSMENT")
                .evidenceConfidence("HIGH")
                .build();

        AiPrompt prompt = registry.buildSkillGapExplanationPrompt(ctx);
        assertThat(prompt.getPromptVersion()).isEqualTo(PromptTemplateRegistry.VERSION_SKILL_GAP_EXPLANATION);
        assertThat(prompt.getUserPrompt()).contains("AWS Cloud Architecture");
        assertThat(prompt.getUserPrompt()).contains("Networking Basics");
    }

    @Test
    @DisplayName("Market explanation prompt enforces provenance and source retention")
    void marketExplanationPrompt() {
        MarketExplanationContext ctx = MarketExplanationContext.builder()
                .careerTitle("Software Engineer")
                .geography("US")
                .medianSalaryUsd("$132,000")
                .projectedGrowthPct("17%")
                .primarySource("BLS OEWS")
                .period("2024")
                .provenanceMap(Map.of("salary", "OBSERVED", "growth", "PROJECTED"))
                .build();

        AiPrompt prompt = registry.buildMarketExplanationPrompt(ctx);
        assertThat(prompt.getPromptVersion()).isEqualTo(PromptTemplateRegistry.VERSION_MARKET_EXPLANATION);
        assertThat(prompt.getUserPrompt()).contains("CRITICAL RULES FOR MARKET DATA");
        assertThat(prompt.getUserPrompt()).contains("BLS OEWS");
    }

    @Test
    @DisplayName("Resource guidance prompt forbids external URL invention")
    void resourceGuidancePrompt() {
        ResourceGuidanceContext ctx = ResourceGuidanceContext.builder()
                .targetCareerTitle("Data Analyst")
                .skillOrTaskTitle("SQL Intermediate")
                .availableResources(List.of(
                        ResourceGuidanceContext.ResourceItem.builder()
                                .title("SQL Mastery")
                                .provider("Coursera")
                                .url("https://coursera.org/sql")
                                .type("COURSE")
                                .costTier("FREE")
                                .build()
                ))
                .build();

        AiPrompt prompt = registry.buildResourceGuidancePrompt(ctx);
        assertThat(prompt.getPromptVersion()).isEqualTo(PromptTemplateRegistry.VERSION_RESOURCE_GUIDANCE);
        assertThat(prompt.getUserPrompt()).contains("Never invent external URLs");
        assertThat(prompt.getUserPrompt()).contains("https://coursera.org/sql");
    }

    @Test
    @DisplayName("Career assistant prompt enforces read-only domain boundaries")
    void careerAssistantPrompt() {
        CareerAssistantContext ctx = CareerAssistantContext.builder()
                .targetCareerTitle("Data Analyst")
                .topCareerMatches(List.of("Data Analyst (85%)"))
                .currentFocusTask("SQL Optimization")
                .userQuestion("Why is Data Analyst my top match?")
                .build();

        AiPrompt prompt = registry.buildCareerAssistantPrompt(ctx);
        assertThat(prompt.getPromptVersion()).isEqualTo(PromptTemplateRegistry.VERSION_CAREER_ASSISTANT);
        assertThat(prompt.getUserPrompt()).contains("You are READ-ONLY");
        assertThat(prompt.getUserPrompt()).contains("Why is Data Analyst my top match?");
    }
}
