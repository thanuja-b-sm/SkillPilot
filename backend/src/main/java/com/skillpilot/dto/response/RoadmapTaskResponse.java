package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoadmapTaskResponse {
    private String id;
    private String milestoneId;
    private Integer taskOrder;
    private String taskType; // LEARN, PRACTICE, BUILD, VALIDATE, REFLECT
    private String title;
    private String description;
    private Double estimatedHours;
    private Integer plannedWeek;
    private String status; // NOT_STARTED, IN_PROGRESS, COMPLETED, BLOCKED, SKIPPED
    private LocalDateTime completedAt;
    private LocalDateTime skippedAt;
    private String note;
    private String sourceRequirementSkillId;
    private String learningOutcome;
    private String effortProvenance;
}
