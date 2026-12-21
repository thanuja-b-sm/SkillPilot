package com.skillpilot.dto.analytics;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerAnalyticsResponse {
    private String window;
    private List<RankedEntityMetric> topViewedCareers;
    private List<RankedEntityMetric> topSavedCareers;
    private List<RankedEntityMetric> topTargetedCareers;
    private List<RankedEntityMetric> mostChangedTargets;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RankedEntityMetric {
        private String entityId;
        private String entityName;
        private long eventCount;
        private long uniqueUsers;
    }
}
