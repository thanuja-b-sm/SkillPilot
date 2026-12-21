package com.skillpilot.dto.analytics;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FunnelResponse {
    private String funnelName;
    private String window;
    private long totalStarted;
    private long totalCompleted;
    private Double overallConversionRate; // e.g., 42.5
    private String coverageStatus; // "SUFFICIENT_DATA" or "INSUFFICIENT_DATA"
    private List<FunnelStepResponse> steps;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class FunnelStepResponse {
        private int stepNumber;
        private String stepName;
        private String eventName;
        private long uniqueUsers;
        private long dropOffCount;
        private Double conversionFromPrevious; // null if step 1 or 0 users
        private Double conversionFromStart;
        private String definition;
    }
}
