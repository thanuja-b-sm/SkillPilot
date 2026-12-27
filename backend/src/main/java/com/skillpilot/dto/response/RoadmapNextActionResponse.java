package com.skillpilot.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoadmapNextActionResponse {
    private String actionType; // CONTINUE_TASK, START_TASK, REVIEW_TASK, ASSESS_SKILL, RESCHEDULE, REGENERATE_ROADMAP, CELEBRATE_COMPLETION
    private String title;
    private String description;
    private String targetTaskId;
    private String targetSkillId;
}
