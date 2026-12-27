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
    private String status; // NOT_CONFIGURED, CONFIGURED, CONNECTION_VERIFIED, AUTHENTICATION_FAILED, DATASET_NOT_IMPORTED, IMPORTED, IMPORT_FAILED, RETIRED
    private String acquisitionMode;
    private String freshnessStatus; // CURRENT, STALE, UNKNOWN, NOT_IMPORTED, RETIRED
    private String currentRelease;
    private String latestImportedRelease;
    private LocalDateTime lastImportedAt;
    private Long publishedRecordCount;
    private Long pendingReviewCount;
    private Long failedRunCount;
    private String recommendedAction;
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
