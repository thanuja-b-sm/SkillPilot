package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExperienceEvidenceDto {
    private String currentJobTitle;
    private String currentIndustry;
    private Integer experienceYears;
    private Integer relevantExperienceYears;
    private String employmentStatus;
    private boolean isRecorded;
    private String source;     // USER_PROVIDED
    private String confidence; // MEDIUM
    private LocalDateTime verifiedAt;
    private LocalDateTime updatedAt;
}
