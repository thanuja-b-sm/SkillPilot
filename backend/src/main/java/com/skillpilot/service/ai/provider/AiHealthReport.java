package com.skillpilot.service.ai.provider;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class AiHealthReport {
    // Exact diagnostic classification: GEMINI_CONNECTED, GEMINI_AUTH_ERROR, GEMINI_PROJECT_DENIED, GEMINI_MODEL_ERROR, GEMINI_QUOTA_ERROR, GEMINI_UNAVAILABLE, FALLBACK_ONLY
    private final String status;
    private final String provider;
    private final String model;
    private final String message;
    private final long latencyMs;
    private final boolean enabled;
    private final String connectionStatus; // CONNECTED / NOT CONNECTED
    private final String fallbackStatus; // AVAILABLE
    private final String currentResponseSource; // GEMINI / FALLBACK
    private final boolean apiKeyPresent;
    private final int apiKeyLength;
    private final LocalDateTime timestamp;
}
