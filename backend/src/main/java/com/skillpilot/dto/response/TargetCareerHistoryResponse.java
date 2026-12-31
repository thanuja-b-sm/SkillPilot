package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TargetCareerHistoryResponse {

    private String id;
    private String careerId;
    private String careerName;
    private String selectionSource;
    private String sourceEvaluationId;
    private LocalDateTime selectedAt;
    private LocalDateTime replacedAt;
}
