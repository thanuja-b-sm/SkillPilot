package com.skillpilot.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillPrerequisiteRequest {

    @NotBlank(message = "Prerequisite skill ID is required")
    private String prerequisiteSkillId;

    private Integer priorityOrder;
}
