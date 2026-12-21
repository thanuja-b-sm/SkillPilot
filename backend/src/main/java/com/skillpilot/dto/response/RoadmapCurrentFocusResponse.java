package com.skillpilot.dto.response;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoadmapCurrentFocusResponse {
    private String taskId;
    private String taskTitle;
    private String taskType;
    private String milestoneId;
    private String milestoneTitle;
    private String skillId;
    private String skillName;
    private Integer plannedWeek;
    private Double estimatedHours;
    private String whyThisMatters;
    @Builder.Default
    private List<String> unblocksSkills = new ArrayList<>();
    private String status;
}
