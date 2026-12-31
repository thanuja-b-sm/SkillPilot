package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoadmapMilestoneResponse {
    private String id;
    private String phaseId;
    private String skillId;
    private String skillName;
    private String title;
    private String description;
    private Integer targetLevel;
    private String priority; // CRITICAL, HIGH, MEDIUM, LOW
    private Double estimatedHours;
    private Double completedHours;
    private Integer startWeek;
    private Integer endWeek;
    private String status; // NOT_STARTED, IN_PROGRESS, COMPLETED, BLOCKED, SKIPPED
    private Integer completionPercentage;
    private Integer tasksCount;
    private Integer completedTasksCount;
    private LocalDateTime completedAt;
    private String effortProvenance;
    private String effortConfidence;

    @Builder.Default
    private List<RoadmapTaskResponse> tasks = new ArrayList<>();
}
