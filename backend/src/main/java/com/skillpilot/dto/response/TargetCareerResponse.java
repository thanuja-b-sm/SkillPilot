package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TargetCareerResponse {

    private String careerId;
    private String careerName;
    private String selectionSource;
    private String sourceEvaluationId;
    private LocalDateTime selectedAt;
    private LocalDateTime updatedAt;
    private Boolean active;
}
