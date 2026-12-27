package com.skillpilot.dto.request;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiExplainCareerRequest {
    private String careerId;
    private String careerTitle;
    private Integer matchScore;
    private List<String> keyStrengths;
    private List<String> keyGaps;
    private String targetRoleGoal;
}
