package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerRoadmapResponse {
    private String id;
    private String userId;
    private String careerId;
    private String careerTitle;
    private String careerCategory;
    private Integer durationMonths;
    private Integer durationWeeks;
    private Integer weeklyHours;
    private Double availableHours;
    private Double planningBudgetHours;
    private Double weeklyCapacityHours;
    private Double weeklyPlannedHours;
    private Integer weeklyUtilization;
    private Double plannedHours;
    private Double completedHours;
    private Double remainingHours;
    private LocalDate startDate;
    private LocalDate expectedEndDate;
    private String status; // ACTIVE, COMPLETED, ARCHIVED, STALE
    private String algorithmVersion;
    private String sourceEvaluationId;
    private String sourceSnapshotSha256;
    private String sourceConfigVersion;
    private Double capacityBufferRatio;
    private Integer versionNumber;
    private String supersedesRoadmapId;
    private String startingLevel;
    private String desiredLevel;
    private String personalInstructions;
    private List<String> preferenceSignals;
    private String pacingProfile;
    private String feasibilityStatus; // REALISTIC, STRETCHED, NOT_FEASIBLE
    private Double estimatedRequiredHours;
    private String feasibilityMessage;
    private Integer suggestedDurationMonths;
    private Integer suggestedWeeklyHours;
    private String planningRationale;
    private Boolean isStale;
    private String staleReason;
    private String staleReasonCode;
    private Boolean hasProvisionalMetadata;
    private Integer provisionalSkillCount;
    private String onTrackStatus; // ON_TRACK, AT_RISK, BEHIND, COMPLETED
    private String onTrackMessage;
    private Integer currentCalendarWeek;
    private Integer progressPercentage;
    private Integer totalMilestonesCount;
    private Integer completedMilestonesCount;
    private Integer totalTasksCount;
    private Integer completedTasksCount;
    private Integer deferredGapsCount;
    private String adaptiveStatus; // ON_TRACK, AT_RISK, BEHIND, ADAPTED, STALE, COMPLETED
    private String gapFingerprint;
    private RoadmapCurrentFocusResponse currentFocus;
    private RoadmapNextActionResponse nextBestAction;

    // Legacy / convenience fields
    private String overallTimeline;
    private Integer overallReadiness;
    private String aiExplanation;

    @Builder.Default
    private List<RoadmapDeferredGapResponse> deferredGaps = new ArrayList<>();

    @Builder.Default
    private List<RoadmapPhaseResponse> phases = new ArrayList<>();

    @Builder.Default
    private List<RoadmapActivityResponse> recentActivity = new ArrayList<>();
}
