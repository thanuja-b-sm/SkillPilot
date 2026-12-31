package com.skillpilot.dto.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminAiProviderSummary {
    private String providerId;
    private String displayName;
    private String type;
    private boolean enabled;
    private String model;
    private String baseUrl;
    private boolean apiKeyConfigured;
    private boolean requireApiKey;
    private boolean eligible;
    private int orderIndex;
    private String configurationMode;
    private String keySource;
    private Integer connectTimeoutMs;
    private Integer timeoutMs;
    private Integer maxOutputTokens;
    private Integer contextWindowTokens;
    private String lastTestStatus;
    private String lastTestMessage;
    private Long lastTestLatencyMs;
    private LocalDateTime lastTestAt;
}
