package com.skillpilot.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.ai.AiStructuredResponse;
import com.skillpilot.service.ai.AiResponseValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AiResponseValidatorTest {

    private AiResponseValidator validator;

    @BeforeEach
    void setUp() {
        validator = new AiResponseValidator(new ObjectMapper());
    }

    @Test
    @DisplayName("Valid JSON with code fences is parsed and stripped correctly")
    void validJsonWithFences() {
        String raw = "```json\n" +
                "{\n" +
                "  \"title\": \"Data Analyst Match Explanation\",\n" +
                "  \"summary\": \"Strong alignment with SQL and Python competencies.\",\n" +
                "  \"keyPoints\": [\"Strength: Analytical Thinking\", \"Development: Cloud Warehousing\"],\n" +
                "  \"nextStep\": \"Complete the Cloud Warehousing roadmap milestone.\",\n" +
                "  \"limitations\": [\"No prior commercial work experience evaluated\"],\n" +
                "  \"groundedFacts\": [\"Fit Score: 82%\", \"Fit Label: STRONG_FIT\"]\n" +
                "}\n" +
                "```";

        Optional<AiStructuredResponse> respOpt = validator.validateAndParse(raw, "gemini-3.8-flash", "career-explanation-v1", Set.of(), "GEMINI");
        assertThat(respOpt).isPresent();

        AiStructuredResponse resp = respOpt.get();
        assertThat(resp.getTitle()).isEqualTo("Data Analyst Match Explanation");
        assertThat(resp.getSummary()).isEqualTo("Strong alignment with SQL and Python competencies.");
        assertThat(resp.getKeyPoints()).hasSize(2);
        assertThat(resp.getNextStep()).contains("Cloud Warehousing");
        assertThat(resp.getLimitations()).hasSize(1);
        assertThat(resp.getGroundedFacts()).hasSize(2);
        assertThat(resp.getSource()).isEqualTo("GEMINI");

        Optional<AiStructuredResponse> otherProvider = validator.validateAndParse(raw, "llama-3.1", "career-explanation-v1", Set.of(), "OPENROUTER");
        assertThat(otherProvider).isPresent();
        assertThat(otherProvider.get().getSource()).isEqualTo("OPENROUTER");
    }

    @Test
    @DisplayName("Prohibited employment guarantee claims are strictly rejected")
    void prohibitedGuaranteeRejected() {
        String raw = "{\n" +
                "  \"title\": \"Career Fit\",\n" +
                "  \"summary\": \"Following this plan will guarantee you will get hired as a Senior Data Scientist.\",\n" +
                "  \"keyPoints\": [\"High demand\"]\n" +
                "}";

        Optional<AiStructuredResponse> respOpt = validator.validateAndParse(raw, "gemini-3.8-flash", "career-explanation-v1", Set.of());
        assertThat(respOpt).isEmpty();
    }

    @Test
    @DisplayName("Guaranteed employment promises are strictly rejected")
    void guaranteedEmploymentRejected() {
        String raw = "{\n" +
                "  \"title\": \"Career Fit\",\n" +
                "  \"summary\": \"This path offers guaranteed employment upon completion.\",\n" +
                "  \"keyPoints\": [\"High demand\"]\n" +
                "}";

        Optional<AiStructuredResponse> respOpt = validator.validateAndParse(raw, "gemini-3.8-flash", "career-explanation-v1", Set.of());
        assertThat(respOpt).isEmpty();
    }

    @Test
    @DisplayName("Hallucinated external URLs not present in context are strictly rejected")
    void hallucinatedUrlRejected() {
        String raw = "{\n" +
                "  \"title\": \"Resource Guidance\",\n" +
                "  \"summary\": \"Check out https://invented-fake-bootcamp.com/course to learn fast.\",\n" +
                "  \"keyPoints\": [\"Fast track\"]\n" +
                "}";

        Set<String> allowedUrls = Set.of("https://coursera.org/learn/data-analytics", "https://official-docs.python.org");

        Optional<AiStructuredResponse> respOpt = validator.validateAndParse(raw, "gemini-3.8-flash", "resource-guidance-v1", allowedUrls);
        assertThat(respOpt).isEmpty();
    }

    @Test
    @DisplayName("Supplied verified URLs from context pass validation")
    void verifiedUrlAllowed() {
        String raw = "{\n" +
                "  \"title\": \"Resource Guidance\",\n" +
                "  \"summary\": \"Start with the official resource at https://coursera.org/learn/data-analytics for core concepts.\",\n" +
                "  \"keyPoints\": [\"Structured curriculum\"]\n" +
                "}";

        Set<String> allowedUrls = Set.of("https://coursera.org/learn/data-analytics");

        Optional<AiStructuredResponse> respOpt = validator.validateAndParse(raw, "gemini-3.8-flash", "resource-guidance-v1", allowedUrls);
        assertThat(respOpt).isPresent();
    }

    @Test
    @DisplayName("Empty or malformed JSON strings are rejected without throwing exceptions")
    void malformedJsonRejected() {
        assertThat(validator.validateAndParse(null, "m", "v", Set.of())).isEmpty();
        assertThat(validator.validateAndParse("", "m", "v", Set.of())).isEmpty();
        assertThat(validator.validateAndParse("This is not JSON", "m", "v", Set.of())).isEmpty();
        assertThat(validator.validateAndParse("{\"invalid\": }", "m", "v", Set.of())).isEmpty();
    }
}
