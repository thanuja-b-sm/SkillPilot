package com.skillpilot.dto.ai;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class SkillGapExplanationContext {
    private final String targetCareerTitle;
    private final String skillId;
    private final String skillName;
    private final Integer requiredLevel;
    private final Integer currentLevel;
    private final String status; // ACQUIRED, DEVELOPING, MISSING, UNASSESSED
    private final Integer priority;
    private final String essentiality;
    private final List<String> prerequisites;
    private final String evidenceSource;
    private final String evidenceConfidence;
}
