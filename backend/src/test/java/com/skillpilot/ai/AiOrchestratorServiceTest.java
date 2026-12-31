package com.skillpilot.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.ai.AiStructuredResponse;
import com.skillpilot.dto.ai.CareerExplanationContext;
import com.skillpilot.dto.ai.MarketExplanationContext;
import com.skillpilot.repository.AIGenerationLogRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.service.ai.*;
import com.skillpilot.service.ai.provider.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AiOrchestratorServiceTest {

    @Mock
    private AiProvider aiProvider;
    @Mock
    private AiContextBuilder contextBuilder;
    @Mock
    private AIGenerationLogRepository logRepository;
    @Mock
    private UserRepository userRepository;

    private PromptTemplateRegistry promptRegistry;
    private AiResponseValidator responseValidator;
    private AiCacheService cacheService;
    private FallbackExplanationService fallbackService;
    private AiOrchestratorService orchestrator;
    private ObjectMapper objectMapper;
    private com.skillpilot.config.GeminiProperties geminiProperties;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        objectMapper = new ObjectMapper();
        promptRegistry = new PromptTemplateRegistry(objectMapper);
        responseValidator = new AiResponseValidator(objectMapper);
        fallbackService = new FallbackExplanationService();

        geminiProperties = new com.skillpilot.config.GeminiProperties();
        geminiProperties.setCacheTtlMinutes(60);
        cacheService = new AiCacheService(geminiProperties);

        orchestrator = new AiOrchestratorService(
                aiProvider,
                contextBuilder,
                promptRegistry,
                responseValidator,
                cacheService,
                fallbackService,
                logRepository,
                userRepository,
                objectMapper,
                geminiProperties
        );

        when(aiProvider.getModel()).thenReturn("gemini-3.8-flash");
        when(aiProvider.getProviderName()).thenReturn("gemini");
        when(aiProvider.getProviderId()).thenReturn("GEMINI");
        when(aiProvider.isEnabled()).thenReturn(true);
    }

    @Test
    @DisplayName("Successful Gemini response is parsed, returned, and cached")
    void successfulResponseCached() {
        CareerExplanationContext ctx = CareerExplanationContext.builder()
                .careerId("data-analyst")
                .careerTitle("Data Analyst")
                .fitScore(85)
                .fitLabel("STRONG_FIT")
                .confidence("HIGH")
                .dimensionScores(Map.of("skills", 80))
                .strengths(List.of("SQL"))
                .limitingEvidence(List.of("AWS"))
                .build();

        when(contextBuilder.buildCareerExplanationContext("user-1", "data-analyst")).thenReturn(ctx);

        String json = "{\n" +
                "  \"title\": \"Match Explanation: Data Analyst\",\n" +
                "  \"summary\": \"Strong SQL skills match requirements.\",\n" +
                "  \"keyPoints\": [\"Core strength in analytics\"],\n" +
                "  \"nextStep\": \"Practice AWS cloud skills.\",\n" +
                "  \"limitations\": [\"No prior commercial work experience\"],\n" +
                "  \"groundedFacts\": [\"Fit Score: 85%\"]\n" +
                "}";

        AiProviderResponse providerResp = AiProviderResponse.builder()
                .rawText(json)
                .model("gemini-3.8-flash")
                .provider("gemini")
                .success(true)
                .latencyMs(250)
                .correlationId("corr-123")
                .build();

        when(aiProvider.generate(any(AiPrompt.class))).thenReturn(providerResp);

        // First call: provider invoked
        AiStructuredResponse resp1 = orchestrator.explainCareer("user-1", "data-analyst");
        assertThat(resp1.isCached()).isFalse();
        assertThat(resp1.getTitle()).isEqualTo("Match Explanation: Data Analyst");
        assertThat(resp1.getSummary()).isEqualTo("Strong SQL skills match requirements.");
        assertThat(resp1.getSource()).isEqualTo("GEMINI");
        assertThat(resp1.getProviderStatus()).isEqualTo("CONNECTED");
        verify(aiProvider, times(1)).generate(any(AiPrompt.class));

        // Second call: served from cache without calling provider
        AiStructuredResponse resp2 = orchestrator.explainCareer("user-1", "data-analyst");
        assertThat(resp2.isCached()).isTrue();
        assertThat(resp2.getTitle()).isEqualTo("Match Explanation: Data Analyst");
        verify(aiProvider, times(1)).generate(any(AiPrompt.class));
    }

    @Test
    @DisplayName("When Gemini API fails (outage/403/timeout), deterministic fallback is returned safely")
    void geminiFailureFallsBackSafely() {
        CareerExplanationContext ctx = CareerExplanationContext.builder()
                .careerId("data-analyst")
                .careerTitle("Data Analyst")
                .fitScore(75)
                .fitLabel("GOOD_FIT")
                .confidence("MEDIUM")
                .dimensionScores(Map.of("skills", 70))
                .strengths(List.of("Python"))
                .limitingEvidence(List.of("Docker"))
                .build();

        when(contextBuilder.buildCareerExplanationContext("user-2", "data-analyst")).thenReturn(ctx);

        AiProviderResponse failedResp = AiProviderResponse.builder()
                .success(false)
                .errorMessage("PERMISSION_DENIED: Your project has been denied access.")
                .model("gemini-3.8-flash")
                .provider("gemini")
                .latencyMs(120)
                .correlationId("corr-fail")
                .build();

        when(aiProvider.generate(any(AiPrompt.class))).thenReturn(failedResp);

        AiStructuredResponse resp = orchestrator.explainCareer("user-2", "data-analyst");
        assertThat(resp).isNotNull();
        assertThat(resp.getSource()).isEqualTo("DETERMINISTIC_FALLBACK");
        assertThat(resp.getProviderStatus()).isEqualTo("FALLBACK");
        assertThat(resp.getTitle()).contains("Deterministic Match Explanation: Data Analyst");
        assertThat(resp.getSummary()).contains("75% (GOOD_FIT)");

        // Verify log was saved with FALLBACK status
        verify(logRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("Market Explanation returns structured fallback if provider unavailable")
    void marketExplanationFallback() {
        MarketExplanationContext ctx = MarketExplanationContext.builder()
                .careerTitle("Data Engineer")
                .geography("US")
                .medianSalaryUsd("$120,000")
                .projectedGrowthPct("15%")
                .totalEmployment("180,000")
                .projectedOpenings("14,000")
                .liveVacanciesAdzuna("12,400")
                .primarySource("BLS")
                .period("2024")
                .provenanceMap(Map.of("salary", "OBSERVED"))
                .build();

        when(contextBuilder.buildMarketExplanationContext("de-1", "US")).thenReturn(ctx);

        AiProviderResponse failedResp = AiProviderResponse.builder()
                .success(false)
                .errorMessage("Timeout")
                .build();

        when(aiProvider.generate(any(AiPrompt.class))).thenReturn(failedResp);

        AiStructuredResponse resp = orchestrator.explainMarket("de-1", "US");
        assertThat(resp).isNotNull();
        assertThat(resp.getSource()).isEqualTo("DETERMINISTIC_FALLBACK");
        assertThat(resp.getProviderStatus()).isEqualTo("FALLBACK");
        assertThat(resp.getTitle()).contains("Market Overview: Data Engineer");
        assertThat(resp.getSummary()).contains("BLS (2024)");
    }

    @Test
    @DisplayName("Orchestrator attributes responses dynamically to non-Gemini provider ID")
    void dynamicProviderAttribution() {
        when(aiProvider.getProviderName()).thenReturn("openrouter");
        when(aiProvider.getProviderId()).thenReturn("OPENROUTER");
        when(aiProvider.getModel()).thenReturn("meta-llama/llama-3.1-8b-instruct:free");

        CareerExplanationContext ctx = CareerExplanationContext.builder()
                .careerId("backend-dev")
                .careerTitle("Backend Developer")
                .fitScore(80)
                .fitLabel("HIGH")
                .confidence("HIGH")
                .dimensionScores(Map.of("interests", 80))
                .strengths(List.of("Java"))
                .limitingEvidence(List.of())
                .build();
        when(contextBuilder.buildCareerExplanationContext("user-or", "backend-dev")).thenReturn(ctx);
        when(aiProvider.generate(any(AiPrompt.class))).thenReturn(AiProviderResponse.builder()
                .success(true)
                .provider("openrouter")
                .model("meta-llama/llama-3.1-8b-instruct:free")
                .rawText("{\"title\":\"Backend Fit\",\"summary\":\"Strong Java alignment.\"}")
                .latencyMs(100)
                .correlationId("corr-or")
                .build());

        AiStructuredResponse resp = orchestrator.explainCareer("user-or", "backend-dev");
        assertThat(resp.getSource()).isEqualTo("OPENROUTER");
        assertThat(resp.getProviderStatus()).isEqualTo("CONNECTED");
    }

    @Test
    @DisplayName("Admin AI status uses dynamic config values, skips live health probe, and does not leak API key length")
    void adminStatusNoKeyLengthLeak() {
        geminiProperties.setApiKey("test-key-39-chars-placeholder-value-123");

        var status = orchestrator.getAdminAiStatus();
        verify(aiProvider, never()).checkHealth();
        assertThat(status.isApiKeyPresent()).isTrue();
        assertThat(status.getApiKeyStatus()).isEqualTo("CONFIGURED");
        assertThat(status.getApiKeyStatus()).doesNotContain("39");
        assertThat(status.getApiKeyLength()).isEqualTo(0);
    }
}
