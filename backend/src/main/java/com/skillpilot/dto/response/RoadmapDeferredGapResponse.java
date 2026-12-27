package com.skillpilot.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoadmapDeferredGapResponse {
    private String skillId;
    private String skillName;
    private Integer currentLevel;
    private Integer requiredLevel;
    private String priority;
    private Double estimatedHours;
    private String reason;
}
