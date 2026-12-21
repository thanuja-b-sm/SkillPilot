package com.skillpilot.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkOrientationSignalDto {
    private String dimension;       // ANALYTICAL, SYSTEMS, CREATIVE, etc.
    private String title;           // e.g. "Systems & Architectural"
    private String description;
    private Double score;           // 0.0 - 100.0 (null if unassessed)
    private String signalLevel;     // STRONG, MODERATE, DEVELOPING, UNASSESSED
    private boolean hasEvidence;
    private String source;          // QUESTIONNAIRE
    private String confidence;      // HIGH
    private int answeredQuestionsCount;
    private int totalRelevantQuestionsCount;
}
