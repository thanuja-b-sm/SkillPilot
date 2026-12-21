package com.skillpilot.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GapAnalysisSummaryResponse {

    private Integer readinessScore; // Demonstrated readiness among assessed skills
    private Integer demonstratedReadinessScore; // Explicit alias
    private Integer overallReadinessScore; // Weighted capability across all requirements
    private Integer evidenceCoverage; // Percentage of requirements assessed (0..100)
    private Integer assessedRequirements;
    private Integer totalRequirements;
    private Integer atBenchmark;
    private Integer priorityGapCount;
    private Integer unassessedRequirements;
    private Integer significantGapCount;
    private Integer developingCount;
}
