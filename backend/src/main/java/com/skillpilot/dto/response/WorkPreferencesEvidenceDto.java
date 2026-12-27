package com.skillpilot.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkPreferencesEvidenceDto {
    private String preferredWorkMode;
    private String preferredEmploymentType;
    private Integer weeklyHoursAvailable;
    private String preferredLearningPace;
    private Integer preferredRoadmapDuration;
    private String careerGoal;
    private boolean isRecorded;
    private String source;     // USER_PROVIDED
    private String confidence; // HIGH
}
