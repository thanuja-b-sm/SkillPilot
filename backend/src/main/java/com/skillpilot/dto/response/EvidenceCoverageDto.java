package com.skillpilot.dto.response;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvidenceCoverageDto {
    private Map<String, String> dimensionCoverage; // Dimension -> COMPLETE, PARTIAL, NONE
    private int totalDimensionsAssessed;
    private int totalDimensionsCount;
    private boolean isBaselineEstablished;
    private String coverageSummary;
}
