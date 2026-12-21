package com.skillpilot.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillPrerequisiteResponse {
    private String id;
    private String skillId;
    private String skillName;
    private String prerequisiteSkillId;
    private String prerequisiteSkillName;
    private Integer priorityOrder;
    private Boolean isActive;
    private LocalDateTime createdAt;
}
