package com.skillpilot.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Request body for configuring an AI provider at runtime.
 * API keys are kept strictly in memory (RUNTIME_ONLY) and excluded from toString().
 */
@Getter
@Setter
@NoArgsConstructor
public class AdminAiProviderConfigRequest {

    private Boolean enabled;

    @Size(max = 200, message = "Model name must be at most 200 characters")
    private String model;

    @Size(max = 500, message = "Base URL must be at most 500 characters")
    private String baseUrl;

    @Size(max = 500, message = "API key must be at most 500 characters")
    private String apiKey;

    private Boolean clearApiKey;

    @Min(value = 1000, message = "Connect timeout must be at least 1000 ms")
    @Max(value = 30000, message = "Connect timeout must be at most 30000 ms")
    private Integer connectTimeoutMs;

    @Min(value = 1000, message = "Request timeout must be at least 1000 ms")
    @Max(value = 180000, message = "Request timeout must be at most 180000 ms")
    private Integer timeoutMs;

    @Min(value = 256, message = "Generation token budget must be at least 256")
    @Max(value = 3072, message = "Generation token budget must be at most 3072")
    private Integer maxOutputTokens;

    @Min(value = 1024, message = "Context window must be at least 1024 tokens")
    @Max(value = 32768, message = "Context window must be at most 32768 tokens")
    private Integer contextWindowTokens;

    @Override
    public String toString() {
        return "AdminAiProviderConfigRequest{" +
                "enabled=" + enabled +
                ", model='" + model + '\'' +
                ", baseUrl='" + baseUrl + '\'' +
                ", apiKey='" + (apiKey != null && !apiKey.isBlank() ? "[REDACTED]" : "") + '\'' +
                ", clearApiKey=" + clearApiKey +
                ", connectTimeoutMs=" + connectTimeoutMs +
                ", timeoutMs=" + timeoutMs +
                ", maxOutputTokens=" + maxOutputTokens +
                ", contextWindowTokens=" + contextWindowTokens +
                '}';
    }
}
