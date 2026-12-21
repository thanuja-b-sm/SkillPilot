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
public class RecommendationRunComparisonResponse {
    private String baseRunId;
    private String targetRunId;
    private LocalDateTime baseGeneratedAt;
    private LocalDateTime targetGeneratedAt;
    private String changeType;
    @Builder.Default
    private List<String> changedDimensions = new ArrayList<>();
    @Builder.Default
    private List<RankingChangeDto> rankingChanges = new ArrayList<>();
    private Boolean topCareerChanged;
    private String baseTopCareer;
    private String targetTopCareer;
    private String summary;
}
