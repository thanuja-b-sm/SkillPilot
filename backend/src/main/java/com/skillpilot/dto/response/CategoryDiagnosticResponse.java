package com.skillpilot.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CategoryDiagnosticResponse {
    private String categoryName;
    private Integer totalRequirements;
    private Integer assessedCount;
    private Integer atBenchmarkCount;
    private Integer gapCount;
    private Integer unassessedCount;
    private Integer categoryReadiness; // 0..100 percentage
}
