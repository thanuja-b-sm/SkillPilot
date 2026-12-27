package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EducationEvidenceDto {
    private String degreeLevel;
    private String majorFieldOfStudy;
    private String institutionName;
    private Integer graduationYear;
    private String educationStatus;
    private boolean isRecorded;
    private String source;     // USER_PROVIDED
    private String confidence; // MEDIUM
    private LocalDateTime verifiedAt;
    private LocalDateTime updatedAt;
}
