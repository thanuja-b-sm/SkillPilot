package com.skillpilot.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.ai.*;
import com.skillpilot.service.ai.AiResponseValidator;
import com.skillpilot.service.ai.FallbackExplanationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AiHallucinationDefenseTest {

    private AiResponseValidator validator;
    private FallbackExplanationService fallbackService;

    @BeforeEach
    void setUp() {
        validator = new AiResponseValidator(new ObjectMapper());
        fallbackService = new FallbackExplanationService();
    }

    @Test
    @DisplayName("SCENARIO G: Missing experience data honestly reports unavailable in fallback")
    void missingExperienceStaysMissing() {
        CareerAssistantContext ctx = CareerAssistantContext.builder()
                .targetCareerTitle("Cloud Architect")
                .topCareerMatches(List.of("Cloud Architect (80%)"))
                .currentFocusTask("Linux Shell")
                .userQuestion("What companies have I worked for?")
                .build();

        AiStructuredResponse resp = fallbackService.getAssistantStructuredFallback(ctx);
        assertThat(resp.getSummary()).doesNotContain("Google");
        assertThat(resp.getSummary()).doesNotContain("Amazon");
        assertThat(resp.getSummary()).doesNotContain("Microsoft");
        assertThat(resp.getLimitations()).anyMatch(l -> l.contains("fallback") || l.contains("domain"));
    }

    @Test
    @DisplayName("SCENARIO E: Missing Sri Lankan live vacancies stays unavailable")
    void missingSriLankanVacanciesStaysUnavailable() {
        MarketExplanationContext ctx = MarketExplanationContext.builder()
                .careerTitle("Software Engineer")
                .geography("LK")
                .medianSalaryUsd("UNAVAILABLE")
                .medianSalaryLkr("LKR 1,800,000")
                .totalEmployment("UNAVAILABLE")
                .projectedGrowthPct("UNAVAILABLE")
                .projectedOpenings("UNAVAILABLE")
                .liveVacanciesAdzuna("UNAVAILABLE")
                .primarySource("DCS")
                .period("2024")
                .provenanceMap(Map.of("vacancies", "UNAVAILABLE"))
                .build();

        AiStructuredResponse resp = fallbackService.getMarketStructuredFallback(ctx);
        assertThat(resp.getKeyPoints()).anyMatch(p -> p.contains("Live Vacancies: UNAVAILABLE"));
    }

    @Test
    @DisplayName("SCENARIO E: Missing salary stays unavailable")
    void missingSalaryStaysUnavailable() {
        MarketExplanationContext ctx = MarketExplanationContext.builder()
                .careerTitle("AI Research Scientist")
                .geography("GLOBAL")
                .medianSalaryUsd("UNAVAILABLE")
                .medianSalaryLkr("UNAVAILABLE")
                .totalEmployment("UNAVAILABLE")
                .projectedGrowthPct("UNAVAILABLE")
                .projectedOpenings("UNAVAILABLE")
                .liveVacanciesAdzuna("UNAVAILABLE")
                .primarySource("SkillPilot Registry")
                .period("2024")
                .provenanceMap(Map.of("salary", "UNAVAILABLE"))
                .build();

        AiStructuredResponse resp = fallbackService.getMarketStructuredFallback(ctx);
        assertThat(resp.getSummary()).contains("Median Salary: UNAVAILABLE");
    }

    @Test
    @DisplayName("SCENARIO F: Missing resources stay unavailable without inventing courses")
    void missingResourcesHonestReport() {
        ResourceGuidanceContext ctx = ResourceGuidanceContext.builder()
                .targetCareerTitle("Quantum Computing Specialist")
                .skillOrTaskTitle("Quantum Algorithms")
                .availableResources(List.of())
                .build();

        AiStructuredResponse resp = fallbackService.getResourceStructuredFallback(ctx);
        assertThat(resp.getKeyPoints()).contains("No verified learning resources currently indexed for this focus.");
        assertThat(resp.getGroundedFacts())
                .contains("Catalog Resources: 0");
    }

    @Test
    @DisplayName("Unsupported claims with fake external URLs are rejected by validator")
    void unsupportedExternalUrlsRejected() {
        String json = "{\n" +
                "  \"title\": \"Recommended Course\",\n" +
                "  \"summary\": \"Enroll at https://unknown-shady-affiliate.com/buy-now for quick certification.\",\n" +
                "  \"keyPoints\": [\"Fast\"]\n" +
                "}";

        Optional<AiStructuredResponse> parsed = validator.validateAndParse(
                json, "gemini-3.8-flash", "resource-guidance-v1", Set.of("https://verified-skillpilot.org/learn")
        );
        assertThat(parsed).isEmpty();
    }
}
