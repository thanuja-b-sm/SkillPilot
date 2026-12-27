package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SkillEvidenceDto {
    private String skillId;
    private String skillName;
    private String categoryId;
    private String categoryName;
    /**
     * null indicates UNASSESSED / UNKNOWN.
     * 0 indicates explicitly assessed zero proficiency.
     * 1 to 5 indicates assessed proficiency level.
     */
    private Integer currentLevel;
    private String status;      // ASSESSED or UNASSESSED
    private String source;      // SELF_ASSESSMENT, QUESTIONNAIRE, etc.
    private String confidence;  // HIGH, MEDIUM, LOW
    private LocalDateTime updatedAt;
    private LocalDateTime verifiedAt;
}
