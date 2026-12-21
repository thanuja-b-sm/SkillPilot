package com.skillpilot.dto.response;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FocusFirstItemResponse {
    private String skillId;
    private String skillName;
    private String categoryName;
    private Integer currentLevel; // null if unassessed
    private Integer requiredLevel;
    private Integer gap; // null if unassessed
    private String status; // AT_BENCHMARK, DEVELOPING, SIGNIFICANT_GAP, UNASSESSED
    private String priority; // CRITICAL, HIGH, MEDIUM, LOW
    private Boolean isEssential;
    private String focusReason;
    private String nextAction;
    private String dependencyStatus; // BLOCKS_OTHER_REQUIREMENTS, BLOCKED_BY_PREREQUISITES, INDEPENDENT, etc.
    @Builder.Default
    private List<String> unblockedSkills = new ArrayList<>();
    @Builder.Default
    private List<String> missingPrerequisites = new ArrayList<>();
}
