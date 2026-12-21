package com.skillpilot.dto.analytics;

import lombok.*;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalyticsOverviewResponse {
    private String window;
    private long totalEvents;
    private long activeUsers;
    private long newUsers;
    private long discoveryCompletions;
    private long targetSelections;
    private long roadmapsGenerated;
    private long tasksCompleted;
    private long resourcesOpened;
    private long aiRequests;
    private long aiFallbacks;
    private long openSupportTickets;
    private String coverageStatus; // "SUFFICIENT_DATA" or "INSUFFICIENT_DATA"
    private List<DailyMetricPoint> dailyActivity;
    private Map<String, String> metricDefinitions;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DailyMetricPoint {
        private String date;
        private long eventCount;
        private long activeUsers;
    }
}
