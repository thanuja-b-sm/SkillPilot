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
public class SkillRequest {
    private String id;

    @NotBlank(message = "Skill name is required")
    private String name;

    private String categoryId;
    private String category;

    private String description;
    private Boolean isActive;
}
