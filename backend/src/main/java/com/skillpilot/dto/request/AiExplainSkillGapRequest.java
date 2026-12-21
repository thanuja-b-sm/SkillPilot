package com.skillpilot.dto.request;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiExplainSkillGapRequest {
    private String careerId;
    private String skillId;
    private String careerTitle;
    private Integer readinessScore;
    private List<String> missingSkills;
}
