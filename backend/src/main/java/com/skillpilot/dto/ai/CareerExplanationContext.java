package com.skillpilot.dto.ai;

import lombok.Builder;
import lombok.Getter;

import java.util.List;
import java.util.Map;

@Getter
@Builder
public class CareerExplanationContext {
    private final String careerId;
    private final String careerTitle;
    private final Integer fitScore;
    private final String fitLabel;
    private final String confidence;
    private final Map<String, Integer> dimensionScores;
    private final List<String> strengths;
    private final List<String> limitingEvidence;
    private final List<String> userInterests;
    private final String educationAlignment;
    private final String experienceRelevance;
    private final String orientationAlignment;
    private final List<String> matchedSkills;
    private final List<String> missingSkills;
    private final String targetGoal;
}
