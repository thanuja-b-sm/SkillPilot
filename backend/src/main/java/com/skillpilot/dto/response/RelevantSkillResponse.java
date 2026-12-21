package com.skillpilot.dto.response;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RelevantSkillResponse {
    private String skillId;
    private String name;
    private String categoryId;
    private String categoryName;
    private String category;
    private String reason;
    private int appearanceCount;
    private Double weightScore;
    private Double relevanceScore;
    private boolean isEssential;
    private int recommendedLevel;
    private int currentLevel;
    private List<String> careerTitles;

    public String getSkillName() {
        return name;
    }
}
