package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TargetCareerEvidenceDto {
    private String careerId;
    private String careerTitle;
    private String category;
    private LocalDateTime selectedAt;
    private String source;
    private String confidence;
}
