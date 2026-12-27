package com.skillpilot.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationRunSummaryResponse {
    private String runId;
    private String userId;
    private String algorithmVersion;
    private String datasetVersion;
    private String status; // CURRENT, SUPERSEDED, FAILED
    private String trigger;
    private Integer resultCount;
    private String topCareerId;
    private String topCareerTitle;
    private Integer topFitScore;
    private String topConfidence;
    private String changeType;
    @Builder.Default
    private List<String> changedDimensions = new ArrayList<>();
    private LocalDateTime generatedAt;
    private String inputFingerprint;
}
