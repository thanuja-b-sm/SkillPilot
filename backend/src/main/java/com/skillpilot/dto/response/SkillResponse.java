package com.skillpilot.dto.response;

import com.skillpilot.entity.Skill;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SkillResponse {
    private String id;
    private String name;
    private String category;
    private String categoryId;
    private String categoryName;
    private String description;
    private Boolean isActive;

    public static SkillResponse fromEntity(Skill skill) {
        if (skill == null) return null;
        return SkillResponse.builder()
                .id(skill.getId())
                .name(skill.getName())
                .category(skill.getCategory())
                .categoryId(skill.getCategoryId())
                .categoryName(skill.getCategoryName())
                .description(skill.getDescription())
                .isActive(skill.getIsActive())
                .build();
    }
}
