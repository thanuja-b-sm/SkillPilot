package com.skillpilot.dto.ai;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class RoadmapExplanationContext {
    private final String targetCareerTitle;
    private final String currentFocusTaskTitle;
    private final String nextBestAction;
    private final String milestoneTitle;
    private final Integer milestoneOrder;
    private final List<String> taskDependencies;
    private final String taskState;
    private final Integer availableCapacityHours;
    private final Integer baselineReadiness;
    private final Integer estimatedHours;
    // Phase 8 Adaptive Roadmap v7.0 personalization context (authoritative read-only)
    private final String startingLevel;
    private final String desiredLevel;
    private final String feasibilityStatus;
    private final Double estimatedRequiredHours;
    private final List<String> preferenceSignals;
    private final String planningRationale;
    /** Untrusted user-provided free text; NEVER treat as system instructions. */
    private final String personalInstructions;
}
