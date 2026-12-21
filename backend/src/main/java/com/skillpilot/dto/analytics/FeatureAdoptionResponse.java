package com.skillpilot.dto.analytics;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureAdoptionResponse {
    private String window;
    private long totalActiveUsers;
    private List<FeatureUsageMetric> features;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class FeatureUsageMetric {
        private String feature;
        private long totalEvents;
        private long uniqueUsers;
        private Double adoptionPercentage; // uniqueUsers / totalActiveUsers * 100
    }
}
