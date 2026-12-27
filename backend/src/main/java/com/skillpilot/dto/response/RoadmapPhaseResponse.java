package com.skillpilot.dto.response;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoadmapPhaseResponse {
    private String id;
    private Integer phaseOrder;
    private String title;
    private String objective;
    private Integer startWeek;
    private Integer endWeek;
    private String status; // NOT_STARTED, IN_PROGRESS, COMPLETED, BLOCKED, SKIPPED
    private Integer completionPercentage;
    private Double estimatedHours;
    private Double completedHours;

    @Builder.Default
    private List<RoadmapMilestoneResponse> milestones = new ArrayList<>();
}
