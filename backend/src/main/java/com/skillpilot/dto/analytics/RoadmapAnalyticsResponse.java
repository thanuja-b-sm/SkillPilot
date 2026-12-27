package com.skillpilot.dto.analytics;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoadmapAnalyticsResponse {
    private String window;
    private long roadmapsGenerated;
    private long roadmapsRegenerated;
    private long tasksStarted;
    private long tasksCompleted;
    private long tasksSkipped;
    private long tasksDeferred;
    private long tasksMoved;
    private Double completionRatio; // completed / (completed + skipped + deferred)
    private String completionRatioDefinition;
    private String coverageStatus; // "SUFFICIENT_DATA" or "INSUFFICIENT_DATA"
}
