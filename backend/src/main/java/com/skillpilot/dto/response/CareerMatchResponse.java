package com.skillpilot.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CareerMatchResponse {

    private String careerId;
    private String careerTitle;
    private CareerResponse career;

    private Integer fitScore;
    private String fitLabel;
    private String confidence;
    private String confidenceLabel;
    private String recommendationLevel;
    private Map<String, Double> dimensionScores;
    private Map<String, String> dimensionExplanations;
    private List<String> confidenceReasons;
    private List<String> strengths;
    private List<String> gaps;
    private Double evidenceCoverage;
    private Double skillCoverage;
    private Integer assessedSkillsCount;
    private Integer totalRequiredSkillsCount;
    private String algorithmVersion;
    private Boolean isExcluded;
    private String userPreference;
    private String fitReason;

    // Backward compatibility aliases
    private Integer matchScore;
    private Integer readinessScore;
    private Boolean isRecommended;
    private List<String> keyStrengths;
    private List<String> keyGaps;
    private String confidenceLevel;
    private String systemCalculatedBadge;
}
