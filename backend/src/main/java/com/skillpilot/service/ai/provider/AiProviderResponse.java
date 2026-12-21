package com.skillpilot.service.ai.provider;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AiProviderResponse {
    private final String rawText;
    private final String model;
    private final String provider;
    private final long latencyMs;
    private final Integer tokenUsage;
    private final boolean success;
    private final String errorMessage;
    private final String correlationId;
}
