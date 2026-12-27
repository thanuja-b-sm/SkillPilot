package com.skillpilot.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RankingChangeDto {
    private String careerId;
    private String careerTitle;
    private Integer baseRank;
    private Integer targetRank;
    private Integer rankDelta;
    private Integer baseFitScore;
    private Integer targetFitScore;
    private Integer scoreDelta;
    private String baseConfidence;
    private String targetConfidence;
    private String status; // MOVED_UP, MOVED_DOWN, UNCHANGED, NEW_ENTRY, DROPPED_OUT
}
