package com.skillpilot.dto.response;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SkillGapAnalysisResponse {

    private CareerResponse career;
    private Integer readinessScore;
    private GapAnalysisSummaryResponse summary;
    private List<SkillRequirementGapResponse> priorities;
    private List<SkillRequirementGapResponse> requirements;
    @Builder.Default
    private List<FocusFirstItemResponse> focusFirst = new java.util.ArrayList<>();
    @Builder.Default
    private List<CategoryDiagnosticResponse> categoryDiagnostics = new java.util.ArrayList<>();
    private Integer evidenceCoverage;
    @Builder.Default
    private String algorithmVersion = "Skill Gap v4.5";

    // Backward compatibility fields
    private Integer skillReadiness;
    private Integer experienceAlignment;
    private Integer educationAlignment;
    private Integer overallReadiness;
    private List<SkillGapItemResponse> skills;
    private List<String> strengths;
    private List<SkillGapItemResponse> missingSkills;
    private Integer totalRequiredSkills;
    private Integer completedSkills;
}
