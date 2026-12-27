package com.skillpilot.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.config.GeminiProperties;
import com.skillpilot.service.ai.provider.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AiProviderTest {

    private GeminiProperties properties;
    private GeminiAiProvider provider;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        properties = new GeminiProperties();
        properties.setApiKey("test-dummy-api-key");
        properties.setModel("gemini-3.8-flash");
        properties.setEnabled(true);
        properties.setTimeoutMs(5000);
        properties.setProjectId("skillpilot-v3-gemini");

        objectMapper = new ObjectMapper();
        provider = new GeminiAiProvider(properties, objectMapper);
    }

    @Test
    @DisplayName("Provider reports correct provider name and configured model")
    void providerNameAndModel() {
        assertThat(provider.getProviderName()).isEqualTo("gemini");
        assertThat(provider.getModel()).isEqualTo("gemini-3.8-flash");
        assertThat(provider.isEnabled()).isTrue();
    }

    @Test
    @DisplayName("API Key is never revealed in masked string or properties helper")
    void apiKeyNeverExposed() {
        String masked = properties.getMaskedApiKey();
        assertThat(masked).doesNotContain("test-dummy-api-key");
        assertThat(masked).contains("...");
        assertThat(masked).startsWith("test");
        assertThat(masked).endsWith("-key");

        properties.setApiKey("");
        assertThat(properties.getMaskedApiKey()).isEqualTo("NOT_CONFIGURED");
    }

    @Test
    @DisplayName("When AI is disabled, generate() returns safe failure without making external call")
    void disabledAiReturnsSafeFailure() {
        properties.setEnabled(false);

        AiPrompt prompt = AiPrompt.builder()
                .systemInstruction("System test")
                .userPrompt("User prompt")
                .promptVersion("test-v1")
                .contextType("TEST")
                .build();

        AiProviderResponse resp = provider.generate(prompt);
        assertThat(resp.isSuccess()).isFalse();
        assertThat(resp.getErrorMessage()).contains("disabled");
        assertThat(resp.getLatencyMs()).isEqualTo(0);
    }

    @Test
    @DisplayName("When API Key is blank, generate() returns safe failure without crashing")
    void missingKeyReturnsSafeFailure() {
        properties.setApiKey("");

        AiPrompt prompt = AiPrompt.builder()
                .systemInstruction("System test")
                .userPrompt("User prompt")
                .promptVersion("test-v1")
                .contextType("TEST")
                .build();

        AiProviderResponse resp = provider.generate(prompt);
        assertThat(resp.isSuccess()).isFalse();
        assertThat(resp.getErrorMessage()).contains("not configured");
    }

    @Test
    @DisplayName("Admin can toggle AI enabled and update model dynamically")
    void adminTogglesAndUpdatesModel() {
        provider.setEnabled(false);
        assertThat(provider.isEnabled()).isFalse();

        provider.setEnabled(true);
        assertThat(provider.isEnabled()).isTrue();

        provider.setModel("gemini-3.5-flash");
        assertThat(provider.getModel()).isEqualTo("gemini-3.5-flash");
    }

    @Test
    @DisplayName("Health check reports DISABLED when disabled by admin")
    void healthCheckWhenDisabled() {
        provider.setEnabled(false);
        AiHealthReport health = provider.checkHealth();
        assertThat(health.getStatus()).isEqualTo("DISABLED");
        assertThat(health.isEnabled()).isFalse();
    }
}
