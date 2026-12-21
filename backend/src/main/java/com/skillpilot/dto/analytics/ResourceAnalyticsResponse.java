package com.skillpilot.dto.analytics;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResourceAnalyticsResponse {
    private String window;
    private long totalOpened;
    private long totalSaved;
    private List<CareerAnalyticsResponse.RankedEntityMetric> topOpenedResources;
    private List<CareerAnalyticsResponse.RankedEntityMetric> topSavedResources;
}
