package com.skillpilot.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SkillRequirementGapResponse {

    private String skillId;
    private String skillName;
    private String categoryName;
    private Integer currentLevel; // null when unassessed
    private Integer requiredLevel;
    private Integer gap;
    private String status; // AT_BENCHMARK, DEVELOPING, SIGNIFICANT_GAP, UNASSESSED
    private String priority; // CRITICAL, HIGH, MEDIUM, LOW
    private Boolean isEssential;
    private String evidenceState;
    private String nextAction;
    private String whyItMatters;
    private Double gapPercentage;
    private String priorityReason;
    private String evidenceSource;
    private String evidenceConfidence;
    private java.time.LocalDateTime lastUpdated;
    private String dependencyStatus;
    @Builder.Default
    private java.util.List<String> unblockedSkills = new java.util.ArrayList<>();
    @Builder.Default
    private java.util.List<String> missingPrerequisites = new java.util.ArrayList<>();
    private String readinessImpact;

    // Backward compatibility aliases
    public Integer getGapAmount() {
        return gap != null ? gap : 0;
    }

    public String getSeverity() {
        return priority != null ? priority.toLowerCase() : "low";
    }

    public String getCategory() {
        return categoryName;
    }

    public String getRecommendedAction() {
        return nextAction;
    }
}
