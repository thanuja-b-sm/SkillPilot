package com.skillpilot.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.config.GeminiProperties;
import com.skillpilot.dto.ai.CareerExplanationContext;
import com.skillpilot.repository.AIGenerationLogRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.service.ai.*;
import com.skillpilot.service.ai.provider.*;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AiProviderChainTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private AiProvider mockProvider(String name, boolean enabled, AiProviderResponse resp) {
        AiProvider p = mock(AiProvider.class);
        when(p.getProviderName()).thenReturn(name);
        when(p.getProviderId()).thenReturn(name.toUpperCase());
        when(p.getModel()).thenReturn(name + "-model");
        when(p.isEnabled()).thenReturn(enabled);
        when(p.generate(any(AiPrompt.class))).thenReturn(resp);
        return p;
    }

    private AiOrchestratorService buildOrchestrator(AiProvider primary, AiProviderChain chain) {
        GeminiProperties props = new GeminiProperties();
        props.setCacheTtlMinutes(60);
        var ctxBuilder = mock(AiContextBuilder.class);
        when(ctxBuilder.buildCareerExplanationContext(any(), any())).thenReturn(
                CareerExplanationContext.builder()
                        .careerId("swe").careerTitle("Software Engineer")
                        .fitScore(80).fitLabel("HIGH").confidence("HIGH")
                        .dimensionScores(Map.of()).strengths(List.of("Java")).limitingEvidence(List.of())
                        .build()
        );
        var orch = new AiOrchestratorService(
                primary, ctxBuilder, new PromptTemplateRegistry(mapper),
                new AiResponseValidator(mapper), new AiCacheService(props),
                new FallbackExplanationService(), mock(AIGenerationLogRepository.class),
                mock(UserRepository.class), mapper, props
        );
        ReflectionTestUtils.setField(orch, "providerChain", chain);
        return orch;
    }

    private AiProviderResponse okResp(String provider, String json) {
        return AiProviderResponse.builder().provider(provider).model(provider + "-m").success(true).rawText(json).latencyMs(50).build();
    }

    private AiProviderResponse failResp(String provider, String err) {
        return AiProviderResponse.builder().provider(provider).model(provider + "-m").success(false).errorMessage(err).latencyMs(50).build();
    }

    @Test
    void openRouterSucceedsFirstWithoutCallingOthers() {
        var or = mockProvider("openrouter", true, okResp("openrouter", "{\"title\":\"T\",\"summary\":\"From OpenRouter.\"}"));
        var gem = mockProvider("gemini", true, okResp("gemini", "{\"title\":\"T\",\"summary\":\"From Gemini.\"}"));
        var ol = mockProvider("ollama", true, okResp("ollama", "{\"title\":\"T\",\"summary\":\"From Ollama.\"}"));

        var chain = new AiProviderChain(List.of("openrouter", "gemini", "ollama"), List.of(or, gem, ol));
        var resp = buildOrchestrator(or, chain).explainCareer("u1", "swe");

        assertThat(resp.getSource()).isEqualTo("OPENROUTER");
        assertThat(resp.getSummary()).isEqualTo("From OpenRouter.");
        verify(or, times(1)).generate(any());
        verify(gem, never()).generate(any());
        verify(ol, never()).generate(any());
    }

    @Test
    void openRouterFailsThenGeminiSucceeds() {
        var or = mockProvider("openrouter", true, failResp("openrouter", "429"));
        var gem = mockProvider("gemini", true, okResp("gemini", "{\"title\":\"T\",\"summary\":\"From Gemini.\"}"));
        var ol = mockProvider("ollama", true, okResp("ollama", "{\"title\":\"T\",\"summary\":\"From Ollama.\"}"));

        var chain = new AiProviderChain(List.of("openrouter", "gemini", "ollama"), List.of(or, gem, ol));
        var resp = buildOrchestrator(or, chain).explainCareer("u1", "swe");

        assertThat(resp.getSource()).isEqualTo("GEMINI");
        verify(or, times(1)).generate(any());
        verify(gem, times(1)).generate(any());
        verify(ol, never()).generate(any());
    }

    @Test
    void cloudProvidersFailThenOllamaSucceeds() {
        var or = mockProvider("openrouter", true, failResp("openrouter", "500"));
        var gem = mockProvider("gemini", true, okResp("gemini", "not-valid-json")); // invalid advances to next
        var ol = mockProvider("ollama", true, okResp("ollama", "{\"title\":\"T\",\"summary\":\"From local Ollama.\"}"));

        var chain = new AiProviderChain(List.of("openrouter", "gemini", "ollama"), List.of(or, gem, ol));
        var resp = buildOrchestrator(or, chain).explainCareer("u1", "swe");

        assertThat(resp.getSource()).isEqualTo("OLLAMA");
        assertThat(resp.getSummary()).isEqualTo("From local Ollama.");
    }

    @Test
    void allProvidersFailReturnsDeterministicFallbackAndSkipsDisabled() {
        var or = mockProvider("openrouter", false, okResp("openrouter", "{\"summary\":\"Should skip\"}"));
        var gem = mockProvider("gemini", true, failResp("gemini", "timeout"));
        var ol = mockProvider("ollama", true, failResp("ollama", "offline"));

        var chain = new AiProviderChain(List.of("openrouter", "gemini", "ollama"), List.of(or, gem, ol));
        assertThat(chain.getOrderedEligibleProviders()).extracting(AiProvider::getProviderId).containsExactly("GEMINI", "OLLAMA");

        var resp = buildOrchestrator(gem, chain).explainCareer("u1", "swe");
        assertThat(resp.getSource()).isEqualTo("DETERMINISTIC_FALLBACK");
        assertThat(resp.getProviderStatus()).isEqualTo("FALLBACK");
        assertThat(resp.getModel()).isNull();
        verify(or, never()).generate(any());
    }

    @Test
    void runtimeOrderChangeTakesEffectWithoutRestartAndSkipsUnconfigured() {
        var unconfiguredSettings = new com.skillpilot.config.AiMultiProviderProperties.ProviderSettings();
        unconfiguredSettings.setProviderId("ollama");
        unconfiguredSettings.setDisplayName("Ollama");
        unconfiguredSettings.setBaseUrl("http://127.0.0.1:11434/v1");
        unconfiguredSettings.setModel("llama3.2:3b");
        unconfiguredSettings.setApiKey("");
        unconfiguredSettings.setEnabled(true);
        unconfiguredSettings.setLocal(true);
        unconfiguredSettings.setRequireApiKey(true); // enabled, but missing required key -> unconfigured
        var unconfigured = new OpenAiCompatibleAiProvider(unconfiguredSettings, mapper);

        var or = mockProvider("openrouter", true, okResp("openrouter", "{\"title\":\"T\",\"summary\":\"From OpenRouter.\"}"));
        var gem = mockProvider("gemini", true, okResp("gemini", "{\"title\":\"T\",\"summary\":\"From Gemini.\"}"));

        var chain = new AiProviderChain(List.of("ollama", "openrouter", "gemini"), List.of(unconfigured, or, gem));
        assertThat(chain.getOrderedEligibleProviders())
                .extracting(AiProvider::getProviderId)
                .containsExactly("OPENROUTER", "GEMINI");

        var orch = buildOrchestrator(or, chain);
        assertThat(orch.explainCareer("u1", "swe").getSource()).isEqualTo("OPENROUTER");

        // Reorder at runtime without recreating orchestrator or chain
        chain.updateOrder(List.of("ollama", "gemini", "openrouter"));
        assertThat(chain.getOrderedEligibleProviders())
                .extracting(AiProvider::getProviderId)
                .containsExactly("GEMINI", "OPENROUTER");
        assertThat(orch.explainCareer("u1", "swe").getSource()).isEqualTo("GEMINI");
    }

    @Test
    void globalAiMasterSwitchOffBlocksAllLlmCallsWithoutDisablingProviders() {
        var or = mockProvider("openrouter", true, okResp("openrouter", "{\"title\":\"T\",\"summary\":\"From OpenRouter.\"}"));
        var gem = mockProvider("gemini", true, okResp("gemini", "{\"title\":\"T\",\"summary\":\"From Gemini.\"}"));
        var chain = new AiProviderChain(List.of("openrouter", "gemini"), List.of(or, gem));
        var logRepo = mock(AIGenerationLogRepository.class);
        var runtime = new AiRuntimeConfigurationService(chain, logRepo);

        var orch = buildOrchestrator(or, chain);
        ReflectionTestUtils.setField(orch, "runtimeConfigurationService", runtime);

        // Global OFF blocks all LLM calls while keeping provider enabled flags intact
        runtime.setGlobalAiEnabled(false);
        var offResp = orch.explainCareer("u1", "swe");
        assertThat(offResp.getSource()).isEqualTo("DETERMINISTIC_FALLBACK");
        assertThat(offResp.getProviderStatus()).isEqualTo("FALLBACK");
        verify(or, never()).generate(any());
        verify(gem, never()).generate(any());
        assertThat(runtime.getProvidersOverview().getGlobalStatus()).isEqualTo("GLOBALLY_DISABLED");
        assertThat(runtime.getProvidersOverview().getFirstEligibleProvider()).isEqualTo("DETERMINISTIC_FALLBACK");
        assertThat(runtime.getProvidersOverview().isFallbackActive()).isTrue();
        // Individual provider flags remain untouched
        assertThat(or.isEnabled()).isTrue();
        assertThat(gem.isEnabled()).isTrue();

        // Global ON permits eligible provider execution again
        runtime.setGlobalAiEnabled(true);
        var onResp = orch.explainCareer("u1", "swe");
        assertThat(onResp.getSource()).isEqualTo("OPENROUTER");
        verify(or, times(1)).generate(any());
        assertThat(runtime.getProvidersOverview().getGlobalStatus()).isEqualTo("READY");
    }
}
