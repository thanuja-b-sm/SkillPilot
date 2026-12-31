package com.skillpilot.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Configuration properties for SkillPilot's multi-provider AI foundation.
 * No API keys are stored in the database; credentials are supplied via environment variables.
 */
@Configuration
@ConfigurationProperties(prefix = "skillpilot.ai")
@Getter
@Setter
public class AiMultiProviderProperties {

    /**
     * Ordered list of provider IDs (case-insensitive) attempted by AiProviderChain.
     * Example: openrouter,gemini,ollama
     */
    private List<String> providerOrder = new ArrayList<>(List.of("gemini", "openrouter", "ollama"));

    /**
     * OpenAI-compatible provider definitions keyed by logical name (e.g. openrouter, ollama).
     * Gemini continues using its existing {@link GeminiProperties} configuration.
     */
    private Map<String, ProviderSettings> providers = new LinkedHashMap<>();

    @Getter
    @Setter
    public static class ProviderSettings {
        private String providerId;
        private String displayName;
        private String baseUrl;
        private String apiKey = "";
        private String model = "";
        private boolean enabled = false;
        private boolean local = false;
        private boolean requireApiKey = true;
        private boolean responseFormatJson = true;
        private int connectTimeoutMs = 5000;
        private int timeoutMs = 30000;
        private double temperature = 0.1;
        private int maxOutputTokens = 1500;
        private Integer contextWindowTokens;
        private String httpReferer = "";
        private String xTitle = "";
    }
}
