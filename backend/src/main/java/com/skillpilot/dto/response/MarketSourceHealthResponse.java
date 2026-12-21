package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketSourceHealthResponse {

    private String source;
    private String displayName;
    private String status; // HEALTHY, DEGRADED, NOT_CONFIGURED, FAILED
    private String currentRelease;
    private String licenseType;
    private String termsUrl;
    private String attributionText;
    private String coverageGeographies;
    private LocalDateTime lastAttemptAt;
    private LocalDateTime lastSuccessAt;
    private LocalDateTime lastFailureAt;
    private String lastError;
    private Integer failureCount;
    private LocalDateTime nextScheduledRefresh;
    private String refreshCadence;
    private Boolean isConfigured;
}
