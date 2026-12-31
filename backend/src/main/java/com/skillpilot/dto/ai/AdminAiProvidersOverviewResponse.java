package com.skillpilot.dto.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminAiProvidersOverviewResponse {
    private boolean globalAiEnabled;
    private String globalStatus;
    private String globalDisabledReason;
    private boolean idleShutdownEnabled;
    private int idleShutdownHours;
    private int idleShutdownMinutes;
    private long idleShutdownTimeoutMinutes;
    private int activeRequestCount;
    private java.time.LocalDateTime lastActivityAt;
    private String configurationMode;
    private String persistenceNotice;
    private List<String> providerOrder;
    private String firstEligibleProvider;
    private String lastActualResponseSource;
    private String lastSuccessfulProvider;
    private String lastSuccessfulModel;
    private boolean fallbackActive;
    private List<AdminAiProviderSummary> providers;
}
