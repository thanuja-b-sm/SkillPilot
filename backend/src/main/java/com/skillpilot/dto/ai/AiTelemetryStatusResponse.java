package com.skillpilot.dto.ai;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
public class AiTelemetryStatusResponse {
    // Diagnostic classification: GEMINI_CONNECTED, GEMINI_AUTH_ERROR, GEMINI_PROJECT_DENIED, GEMINI_MODEL_ERROR, GEMINI_QUOTA_ERROR, GEMINI_UNAVAILABLE, FALLBACK_ONLY
    private final String status;
    private final String connectionStatus; // CONNECTED / NOT CONNECTED
    private final String fallbackStatus; // AVAILABLE
    private final String currentResponseSource; // GEMINI / FALLBACK
    private final String provider;
    private final String configuredModel;
    private final boolean enabled;
    private final boolean globalAiEnabled;
    private final boolean fallbackActive;
    private final String firstEligibleProvider;
    private final String lastActualResponseSource;
    private final String lastSuccessfulProvider;
    private final String lastSuccessfulModel;
    private final boolean apiKeyPresent;
    private final int apiKeyLength;
    private final String apiKeyStatus; // e.g. "CONFIGURED" or masked, NEVER raw secret
    private final int timeoutMs;
    private final double temperature;
    private final int maxOutputTokens;
    private final int cacheTtlMinutes;
    private final List<String> supportedPromptVersions;
    private final long totalRequests;
    private final long successfulRequests;
    private final long failureRequests;
    private final Double averageLatencyMs;
    private final LocalDateTime lastSuccessfulRequest;
    private final String lastErrorMessage;
    private final LocalDateTime lastRequestTime;
    private final LocalDateTime lastProviderTest;
    private final String lastProviderError;
    private final List<java.util.Map<String, Object>> providers;
}
