package com.skillpilot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.config.RoadmapProperties;
import com.skillpilot.dto.guidance.Phase4Dtos.TargetGapAnalysisDto;
import com.skillpilot.dto.response.*;
import com.skillpilot.entity.*;
import com.skillpilot.repository.SkillLearningProfileRepository;
import com.skillpilot.repository.SkillPrerequisiteRepository;
import com.skillpilot.service.guidance.CareerReadinessEngine;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Deterministic, capacity-aware, Phase-4-driven Roadmap Generation Engine (v6.0).
 *
 * AUTHORITATIVE SOURCE:
 * - Consumes Phase 4 TargetGapAnalysisDto directly; never recalculates readiness or suitability.
 * - Preserves NULL/unassessed proficiency strictly (never coerced to 0).
 * - Uses persisted configurable capacity buffer ratio (default 0.85 -> 15% buffer).
 * - Single deterministic rounding policy: HALF_UP to 1 decimal place (round1).
 * - Kahn's DAG topological ordering with explicit cycle detection (never breaks cycles silently).
 * - Tracks explicit metadata provenance (CURATED_V17 / SME_REVIEWED vs PROVISIONAL_FALLBACK).
 */
@Component
@RequiredArgsConstructor
public class RoadmapGenerationEngine {

    public static final String ALGORITHM_VERSION = "Adaptive Roadmap v7.0";
    public static final double CAPACITY_PLANNING_BUFFER = 0.85; // Default 85% planned, 15% buffer

    // Centralized provisional fallback constants for skills lacking skill_learning_profiles (e.g., 10 V46 skills).
    // These are NOT curated facts and are always flagged as PROVISIONAL_FALLBACK / PROVISIONAL.
    public static final int PROVISIONAL_FALLBACK_HOURS_PER_LEVEL = 12;
    public static final int PROVISIONAL_FALLBACK_VALIDATION_HOURS = 4;
    public static final String PROVISIONAL_FALLBACK_DIFFICULTY = "INTERMEDIATE";
    public static final String EFFORT_PROVENANCE_PROVISIONAL = "PROVISIONAL_FALLBACK";
    public static final String CONFIDENCE_PROVISIONAL = "PROVISIONAL";

    private final SkillPrerequisiteRepository prerequisiteRepository;
    private final SkillLearningProfileRepository learningProfileRepository;
    private final ObjectMapper objectMapper;

    @Data
    @Builder
    public static class PlannedGap {
        private String skillId;
        private String skillName;
        private String category;
        private Integer currentLevel; // NULL strictly preserved for unassessed skills
        private Integer requiredLevel;
        private int levelGap;
        private boolean isUnassessed;
        private boolean isEssential;
        private String priority; // CRITICAL, HIGH, MEDIUM, LOW
        private int priorityRank; // 1 = CRITICAL, 2 = HIGH, 3 = MEDIUM, 4 = LOW
        private int focusFirstRank; // 0, 1, 2... or 999
        private boolean isBlocker; // true if it blocks downstream requirements
        @Builder.Default
        private List<String> unblockedSkills = new ArrayList<>();
        private double estimatedEffort; // hours
        private String difficulty;
        private String effortProvenance; // CURATED_V17, SME_REVIEWED, PROVISIONAL_DEFAULT, PROVISIONAL_FALLBACK
        private String effortConfidence; // HIGH, MEDIUM, LOW, PROVISIONAL
        private Set<String> prerequisites;
        private String focusReason;
    }

    public RoadmapGenerationEngine() {
        this.prerequisiteRepository = null;
        this.learningProfileRepository = null;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Single deterministic rounding policy shared with frontend preview:
     * Round half-up to 1 decimal place.
     */
    public static double round1(double val) {
        return BigDecimal.valueOf(val).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    /**
     * Authoritative Stage 7.2/8.4 generator consuming Phase 4 TargetGapAnalysisDto directly
     * (backward-compatible 5-arg overload defaulting to INTERMEDIATE goal & no free-text preferences).
     */
    public CareerRoadmapResponse generateRoadmapFromPhase4(
            Career career,
            TargetGapAnalysisDto gapAnalysis,
            int durationMonths,
            int weeklyHours,
            BigDecimal capacityBufferRatio) {
        return generateRoadmapFromPhase4(career, gapAnalysis, durationMonths, weeklyHours,
                capacityBufferRatio, RoadmapPersonalizationPlanner.LEVEL_INTERMEDIATE, null);
    }

    /**
     * Personalized Adaptive Roadmap v7.0 generator.
     * Materially differentiates task mix, pacing, chunk sizing, consolidation/validation depth,
     * and feasibility across desiredLevel, durationMonths, weeklyHours, and personalInstructions.
     */
    public CareerRoadmapResponse generateRoadmapFromPhase4(
            Career career,
            TargetGapAnalysisDto gapAnalysis,
            int durationMonths,
            int weeklyHours,
            BigDecimal capacityBufferRatio,
            String desiredLevel,
            String personalInstructions) {

        if (gapAnalysis == null || !gapAnalysis.hasEvaluation()) {
            throw new IllegalArgumentException("Phase 4 evaluation is required before generating a roadmap.");
        }
        if (durationMonths != 3 && durationMonths != 6 && durationMonths != 12) {
            throw new IllegalArgumentException("Roadmap duration must be 3, 6, or 12 months.");
        }
        if (weeklyHours < 2 || weeklyHours > 60) {
            throw new IllegalArgumentException("Weekly learning capacity must be between 2 and 60 hours.");
        }

        BigDecimal bufferBd = capacityBufferRatio != null
                ? capacityBufferRatio
                : RoadmapProperties.DEFAULT_CAPACITY_BUFFER_RATIO;
        if (bufferBd.compareTo(RoadmapProperties.MIN_CAPACITY_BUFFER_RATIO) < 0
                || bufferBd.compareTo(RoadmapProperties.MAX_CAPACITY_BUFFER_RATIO) > 0) {
            throw new IllegalArgumentException("Capacity buffer ratio must be between 0.50 and 1.00.");
        }
        double bufferRatio = bufferBd.doubleValue();

        String startingLevel = RoadmapPersonalizationPlanner.deriveStartingLevel(gapAnalysis);
        String normalizedDesired = RoadmapPersonalizationPlanner.normalizeDesiredLevel(desiredLevel);
        String cleanInstructions = (personalInstructions != null && !personalInstructions.isBlank())
                ? personalInstructions.trim() : null;
        RoadmapPersonalizationPlanner.StructuredPreferences prefs =
                RoadmapPersonalizationPlanner.parseInstructions(cleanInstructions);

        int durationWeeks = durationMonths == 3 ? 12 : (durationMonths == 6 ? 24 : 52);
        double availableHours = (double) (durationWeeks * weeklyHours);
        double planningBudget = round1(availableHours * bufferRatio);
        double weeklyCapacity = round1(weeklyHours * bufferRatio);

        RoadmapPersonalizationPlanner.TaskMix taskMix = RoadmapPersonalizationPlanner.computeTaskMix(
                durationMonths, weeklyHours, weeklyCapacity, normalizedDesired, prefs);

        Map<String, Set<String>> prereqMap = loadActivePrerequisiteMap();
        List<PlannedGap> candidateGaps = extractCandidateGapsFromPhase4(gapAnalysis, prereqMap);
        for (PlannedGap gap : candidateGaps) {
            int adjustedTarget = RoadmapPersonalizationPlanner.resolveTargetLevel(
                    gap.getRequiredLevel() != null ? gap.getRequiredLevel() : 3,
                    gap.isEssential(),
                    normalizedDesired);
            int curLevel = gap.getCurrentLevel() != null ? gap.getCurrentLevel() : 0;
            int effectiveLevelGap = gap.isUnassessed()
                    ? Math.max(1, adjustedTarget)
                    : Math.max(1, adjustedTarget - curLevel);
            gap.setRequiredLevel(adjustedTarget);
            gap.setLevelGap(effectiveLevelGap);
            gap.setEstimatedEffort(round1(gap.getEstimatedEffort() * taskMix.effortDepthMultiplier()));
        }
        List<PlannedGap> sortedGaps = orderGapsByPrerequisitesAndPriority(candidateGaps);

        long provisionalCount = candidateGaps.stream()
                .filter(g -> EFFORT_PROVENANCE_PROVISIONAL.equals(g.getEffortProvenance()))
                .count();

        double totalEstimatedRequiredHours = round1(sortedGaps.stream()
                .mapToDouble(PlannedGap::getEstimatedEffort).sum());
        RoadmapPersonalizationPlanner.FeasibilityResult feasibility =
                RoadmapPersonalizationPlanner.assessFeasibility(
                        totalEstimatedRequiredHours, planningBudget,
                        durationMonths, durationWeeks, weeklyHours, bufferRatio, normalizedDesired);

        double[] weekLoad = new double[durationWeeks + 1];
        List<RoadmapMilestoneResponse> scheduledMilestones = new ArrayList<>();
        List<RoadmapDeferredGapResponse> deferredGaps = new ArrayList<>();
        double accumulatedHours = 0.0;
        int currentWeekPointer = 1;

        double maxTaskHours = taskMix.maxTaskHours();

        for (PlannedGap gap : sortedGaps) {
            List<RoadmapTaskResponse> candidateTasks = buildTasksForGap(gap, maxTaskHours, taskMix);
            double gapTotalHours = round1(candidateTasks.stream().mapToDouble(RoadmapTaskResponse::getEstimatedHours).sum());

            if (round1(accumulatedHours + gapTotalHours) > planningBudget) {
                deferredGaps.add(RoadmapDeferredGapResponse.builder()
                        .skillId(gap.getSkillId())
                        .skillName(gap.getSkillName())
                        .currentLevel(gap.getCurrentLevel())
                        .requiredLevel(gap.getRequiredLevel())
                        .priority(gap.getPriority())
                        .estimatedHours(gapTotalHours)
                        .reason(String.format("Exceeds %d-month planning budget (%.1f hrs at %.0f%% capacity)",
                                durationMonths, planningBudget, bufferRatio * 100.0))
                        .build());
                continue;
            }

            double[] trialWeekLoad = Arrays.copyOf(weekLoad, weekLoad.length);
            int trialWeek = currentWeekPointer;
            boolean canFit = true;

            for (RoadmapTaskResponse task : candidateTasks) {
                int placedWeek = -1;
                for (int w = trialWeek; w <= durationWeeks; w++) {
                    if (round1(trialWeekLoad[w] + task.getEstimatedHours()) <= weeklyCapacity) {
                        placedWeek = w;
                        break;
                    }
                }
                if (placedWeek == -1 || placedWeek > durationWeeks) {
                    canFit = false;
                    break;
                }
                trialWeekLoad[placedWeek] = round1(trialWeekLoad[placedWeek] + task.getEstimatedHours());
                task.setPlannedWeek(placedWeek);
                trialWeek = placedWeek;
            }

            if (!canFit) {
                deferredGaps.add(RoadmapDeferredGapResponse.builder()
                        .skillId(gap.getSkillId())
                        .skillName(gap.getSkillName())
                        .currentLevel(gap.getCurrentLevel())
                        .requiredLevel(gap.getRequiredLevel())
                        .priority(gap.getPriority())
                        .estimatedHours(gapTotalHours)
                        .reason(String.format("Cannot fit within %d weeks without exceeding weekly planned capacity (%.1f hrs/wk)",
                                durationWeeks, weeklyCapacity))
                        .build());
                continue;
            }

            weekLoad = trialWeekLoad;
            accumulatedHours = round1(accumulatedHours + gapTotalHours);
            currentWeekPointer = candidateTasks.get(candidateTasks.size() - 1).getPlannedWeek();

            int mStartWeek = candidateTasks.stream().mapToInt(RoadmapTaskResponse::getPlannedWeek).min().orElse(1);
            int mEndWeek = candidateTasks.stream().mapToInt(RoadmapTaskResponse::getPlannedWeek).max().orElse(1);

            String milestoneTitle = String.format("Master %s Capability (Target Level %d)", gap.getSkillName(), gap.getRequiredLevel());
            String milestoneDesc = String.format("Bridge capability gap in %s from %s to required Level %d for %s.",
                    gap.getSkillName(),
                    gap.isUnassessed() ? "unassessed baseline" : "current Level " + gap.getCurrentLevel(),
                    gap.getRequiredLevel(),
                    career.getTitle());

            scheduledMilestones.add(RoadmapMilestoneResponse.builder()
                    .skillId(gap.getSkillId())
                    .skillName(gap.getSkillName())
                    .title(milestoneTitle)
                    .description(milestoneDesc)
                    .targetLevel(gap.getRequiredLevel())
                    .priority(gap.getPriority())
                    .estimatedHours(gapTotalHours)
                    .completedHours(0.0)
                    .startWeek(mStartWeek)
                    .endWeek(mEndWeek)
                    .status("NOT_STARTED")
                    .completionPercentage(0)
                    .tasksCount(candidateTasks.size())
                    .completedTasksCount(0)
                    .effortProvenance(gap.getEffortProvenance())
                    .effortConfidence(gap.getEffortConfidence())
                    .tasks(candidateTasks)
                    .build());
        }

        if (scheduledMilestones.isEmpty()) {
            scheduledMilestones.add(createBenchmarkCapstoneMilestone(career, durationWeeks, weeklyCapacity, planningBudget));
        }

        int phaseCount = durationMonths == 3 ? 3 : (durationMonths == 6 ? 4 : 5);
        List<RoadmapPhaseResponse> phases = partitionMilestonesIntoPhases(career, scheduledMilestones, durationWeeks, phaseCount);

        double totalPlannedHours = round1(phases.stream().mapToDouble(RoadmapPhaseResponse::getEstimatedHours).sum());
        double weeklyPlannedHours = round1(weekLoad[1]);
        int weeklyUtilization = weeklyCapacity > 0.0 ? (int) Math.round((weeklyPlannedHours / weeklyCapacity) * 100) : 0;

        LocalDate startDate = LocalDate.now();
        LocalDate expectedEndDate = startDate.plusWeeks(durationWeeks);

        int totalMilestones = phases.stream().mapToInt(p -> p.getMilestones().size()).sum();
        int totalTasks = phases.stream().flatMap(p -> p.getMilestones().stream()).mapToInt(m -> m.getTasks().size()).sum();

        String gapFingerprint = calculateGapFingerprint(career.getId(), durationMonths, weeklyHours, candidateGaps);

        RoadmapTaskResponse firstTask = phases.isEmpty() || phases.get(0).getMilestones().isEmpty() || phases.get(0).getMilestones().get(0).getTasks().isEmpty()
                ? null : phases.get(0).getMilestones().get(0).getTasks().get(0);
        RoadmapMilestoneResponse firstMilestone = phases.isEmpty() || phases.get(0).getMilestones().isEmpty()
                ? null : phases.get(0).getMilestones().get(0);

        RoadmapCurrentFocusResponse initialFocus = null;
        RoadmapNextActionResponse initialNextAction = null;
        if (firstTask != null && firstMilestone != null) {
            PlannedGap topGap = sortedGaps.isEmpty() ? null : sortedGaps.get(0);
            String whyItMatters = (topGap != null && topGap.isBlocker() && !topGap.getUnblockedSkills().isEmpty())
                    ? String.format("Foundational prerequisite for %s. Blocks downstream target-career requirements.",
                            String.join(", ", topGap.getUnblockedSkills()))
                    : (topGap != null && topGap.isEssential()
                        ? "Essential target-career requirement identified by your Phase 4 evaluation."
                        : "Priority milestone to build practical competence for " + career.getTitle() + ".");

            initialFocus = RoadmapCurrentFocusResponse.builder()
                    .taskId(firstTask.getId())
                    .taskTitle(firstTask.getTitle())
                    .taskType(firstTask.getTaskType())
                    .milestoneId(firstMilestone.getId())
                    .milestoneTitle(firstMilestone.getTitle())
                    .skillId(firstMilestone.getSkillId())
                    .skillName(firstMilestone.getSkillName())
                    .plannedWeek(firstTask.getPlannedWeek())
                    .estimatedHours(firstTask.getEstimatedHours())
                    .whyThisMatters(whyItMatters)
                    .unblocksSkills(topGap != null ? topGap.getUnblockedSkills() : Collections.emptyList())
                    .status("NOT_STARTED")
                    .build();

            initialNextAction = RoadmapNextActionResponse.builder()
                    .actionType("START_TASK")
                    .title("Start: " + firstTask.getTitle())
                    .description(String.format("Begin Week 1 focus: %s (~%.1f hrs)", firstTask.getTitle(), firstTask.getEstimatedHours()))
                    .targetTaskId(firstTask.getId())
                    .targetSkillId(firstMilestone.getSkillId())
                    .build();
        }

        int bufferPct = (int) Math.round((1.0 - bufferRatio) * 100.0);
        Integer readinessInt = gapAnalysis.readinessScore() != null
                ? gapAnalysis.readinessScore().setScale(0, RoundingMode.HALF_UP).intValue()
                : null;

        return CareerRoadmapResponse.builder()
                .careerId(career.getId())
                .careerTitle(career.getTitle())
                .careerCategory(career.getCategory())
                .durationMonths(durationMonths)
                .durationWeeks(durationWeeks)
                .weeklyHours(weeklyHours)
                .availableHours(availableHours)
                .planningBudgetHours(planningBudget)
                .weeklyCapacityHours(weeklyCapacity)
                .weeklyPlannedHours(weeklyPlannedHours)
                .weeklyUtilization(weeklyUtilization)
                .capacityBufferRatio(bufferRatio)
                .plannedHours(totalPlannedHours)
                .completedHours(0.0)
                .remainingHours(totalPlannedHours)
                .startDate(startDate)
                .expectedEndDate(expectedEndDate)
                .status("ACTIVE")
                .adaptiveStatus("ON_TRACK")
                .algorithmVersion(ALGORITHM_VERSION)
                .sourceEvaluationId(gapAnalysis.evaluationId())
                .sourceSnapshotSha256(gapAnalysis.inputSnapshotSha256())
                .sourceConfigVersion(gapAnalysis.configVersion())
                .gapFingerprint(gapFingerprint)
                .startingLevel(startingLevel)
                .desiredLevel(normalizedDesired)
                .personalInstructions(cleanInstructions)
                .preferenceSignals(prefs.matchedSignals())
                .pacingProfile(taskMix.pacingProfile())
                .feasibilityStatus(feasibility.status())
                .estimatedRequiredHours(feasibility.estimatedRequiredHours())
                .feasibilityMessage(feasibility.message())
                .suggestedDurationMonths(feasibility.suggestedDurationMonths())
                .suggestedWeeklyHours(feasibility.suggestedWeeklyHours())
                .planningRationale(RoadmapPersonalizationPlanner.buildRationale(
                        career.getTitle(), startingLevel, normalizedDesired,
                        durationMonths, weeklyHours, taskMix, feasibility, prefs,
                        scheduledMilestones.size(), deferredGaps.size(), provisionalCount))
                .currentFocus(initialFocus)
                .nextBestAction(initialNextAction)
                .isStale(false)
                .staleReason(null)
                .staleReasonCode(null)
                .hasProvisionalMetadata(provisionalCount > 0)
                .provisionalSkillCount((int) provisionalCount)
                .onTrackStatus("ON_TRACK")
                .onTrackMessage(String.format("Roadmap initialized from Phase 4 evaluation. Plan allocates %.1f hours over %d weeks (%.1f hrs/week with %d%% buffer).",
                        totalPlannedHours, durationWeeks, weeklyCapacity, bufferPct))
                .currentCalendarWeek(1)
                .progressPercentage(0)
                .totalMilestonesCount(totalMilestones)
                .completedMilestonesCount(0)
                .totalTasksCount(totalTasks)
                .completedTasksCount(0)
                .deferredGapsCount(deferredGaps.size())
                .deferredGaps(deferredGaps)
                .phases(phases)
                .recentActivity(new ArrayList<>())
                .overallTimeline(durationMonths + " Months Roadmap")
                .overallReadiness(readinessInt)
                .aiExplanation(null)
                .build();
    }

    /**
     * Public helper for adaptive replanning to convert newly unmet Phase 4 gaps into PlannedGap models
     * ordered by the same deterministic DAG + priority rules.
     */
    public List<PlannedGap> buildOrderedPhase4Gaps(TargetGapAnalysisDto gapAnalysis, Set<String> excludeSkillIds) {
        Map<String, Set<String>> prereqMap = loadActivePrerequisiteMap();
        List<PlannedGap> all = extractCandidateGapsFromPhase4(gapAnalysis, prereqMap);
        if (excludeSkillIds != null && !excludeSkillIds.isEmpty()) {
            all = all.stream()
                    .filter(g -> !excludeSkillIds.contains(g.getSkillId()))
                    .collect(Collectors.toList());
        }
        return orderGapsByPrerequisitesAndPriority(all);
    }

    public List<RoadmapTaskResponse> buildTasksForPlannedGap(PlannedGap gap, double maxTaskHours) {
        return buildTasksForGap(gap, maxTaskHours);
    }

    public Map<String, Set<String>> loadActivePrerequisiteMap() {
        List<SkillPrerequisite> allPrereqs = prerequisiteRepository != null
                ? prerequisiteRepository.findByIsActiveTrueOrderByPriorityOrderAsc()
                : Collections.emptyList();
        Map<String, Set<String>> prereqMap = new HashMap<>();
        for (SkillPrerequisite sp : allPrereqs) {
            prereqMap.computeIfAbsent(sp.getSkill().getId(), k -> new LinkedHashSet<>())
                    .add(sp.getPrerequisiteSkill().getId());
        }
        return prereqMap;
    }

    private List<PlannedGap> extractCandidateGapsFromPhase4(
            TargetGapAnalysisDto gapAnalysis,
            Map<String, Set<String>> prereqMap) {

        List<PlannedGap> gaps = new ArrayList<>();
        if (gapAnalysis == null) {
            return gaps;
        }

        // Build reverse blocker map (skillId -> skills it unblocks)
        Map<String, List<String>> unblocksMap = new HashMap<>();
        if (prerequisiteRepository != null) {
            for (SkillPrerequisite sp : prerequisiteRepository.findByIsActiveTrueOrderByPriorityOrderAsc()) {
                String prereqId = sp.getPrerequisiteSkill().getId();
                String depName = sp.getSkill().getName() != null ? sp.getSkill().getName() : sp.getSkill().getId();
                unblocksMap.computeIfAbsent(prereqId, k -> new ArrayList<>()).add(depName);
            }
        }

        List<CareerReadinessEngine.SkillGapItem> combined = new ArrayList<>();
        if (gapAnalysis.essentialGaps() != null) combined.addAll(gapAnalysis.essentialGaps());
        if (gapAnalysis.supportingGaps() != null) combined.addAll(gapAnalysis.supportingGaps());
        if (gapAnalysis.unassessedSkills() != null) combined.addAll(gapAnalysis.unassessedSkills());

        Set<String> seen = new HashSet<>();
        for (CareerReadinessEngine.SkillGapItem item : combined) {
            if (item == null || item.skillId() == null || !seen.add(item.skillId())) {
                continue;
            }
            boolean isUnassessed = item.effectiveProficiency() == null;
            int requiredLevel = Math.max(1, item.requiredLevel());
            int levelGap = isUnassessed
                    ? requiredLevel
                    : (item.levelDeficit() != null && item.levelDeficit() > 0
                        ? item.levelDeficit()
                        : Math.max(1, requiredLevel - item.effectiveProficiency()));

            List<String> unblocked = unblocksMap.getOrDefault(item.skillId(), Collections.emptyList());
            boolean isBlocker = !unblocked.isEmpty();
            boolean isEssential = item.isEssential();

            String priority;
            int priorityRank;
            if (isEssential && (levelGap >= 2 || isBlocker)) {
                priority = "CRITICAL";
                priorityRank = 1;
            } else if (isEssential) {
                priority = "HIGH";
                priorityRank = 2;
            } else if (levelGap >= 2 || isUnassessed) {
                priority = "MEDIUM";
                priorityRank = 3;
            } else {
                priority = "LOW";
                priorityRank = 4;
            }

            Optional<SkillLearningProfile> profileOpt = learningProfileRepository != null
                    ? learningProfileRepository.findBySkillIdAndIsActiveTrue(item.skillId())
                    : Optional.empty();

            int hoursPerLevel = profileOpt.map(SkillLearningProfile::getEstimatedHoursPerLevel)
                    .orElse(PROVISIONAL_FALLBACK_HOURS_PER_LEVEL);
            int validationHours = profileOpt.map(SkillLearningProfile::getValidationHours)
                    .orElse(PROVISIONAL_FALLBACK_VALIDATION_HOURS);
            String difficulty = profileOpt.map(SkillLearningProfile::getDifficulty)
                    .orElse(PROVISIONAL_FALLBACK_DIFFICULTY);
            String effortProvenance = profileOpt.map(p -> p.getProvenance() != null ? p.getProvenance() : "CURATED_V17")
                    .orElse(EFFORT_PROVENANCE_PROVISIONAL);
            String effortConfidence = profileOpt.map(p -> p.getConfidence() != null ? p.getConfidence() : "MEDIUM")
                    .orElse(CONFIDENCE_PROVISIONAL);

            double estimatedEffort = round1((levelGap * hoursPerLevel) + validationHours);
            Set<String> prereqs = new LinkedHashSet<>(prereqMap.getOrDefault(item.skillId(), Collections.emptySet()));

            gaps.add(PlannedGap.builder()
                    .skillId(item.skillId())
                    .skillName(item.skillName() != null ? item.skillName() : item.skillId())
                    .currentLevel(item.effectiveProficiency()) // strictly NULL when unassessed
                    .requiredLevel(requiredLevel)
                    .levelGap(levelGap)
                    .isUnassessed(isUnassessed)
                    .isEssential(isEssential)
                    .priority(priority)
                    .priorityRank(priorityRank)
                    .focusFirstRank(isBlocker ? 0 : 999)
                    .isBlocker(isBlocker)
                    .unblockedSkills(unblocked)
                    .estimatedEffort(estimatedEffort)
                    .difficulty(difficulty)
                    .effortProvenance(effortProvenance)
                    .effortConfidence(effortConfidence)
                    .prerequisites(prereqs)
                    .build());
        }

        return gaps;
    }

    public CareerRoadmapResponse generateRoadmap(Career career, SkillGapAnalysisResponse gapAnalysis, int durationMonths) {
        return generateRoadmap(career, gapAnalysis, durationMonths, 8);
    }

    public CareerRoadmapResponse generateRoadmap(
            Career career,
            SkillGapAnalysisResponse gapAnalysis,
            int durationMonths,
            int weeklyHours) {

        if (durationMonths != 3 && durationMonths != 6 && durationMonths != 12) {
            throw new IllegalArgumentException("Roadmap duration must be 3, 6, or 12 months.");
        }
        if (weeklyHours < 2 || weeklyHours > 60) {
            throw new IllegalArgumentException("Weekly learning capacity must be between 2 and 60 hours.");
        }

        int durationWeeks = durationMonths == 3 ? 12 : (durationMonths == 6 ? 24 : 52);
        double availableHours = (double) (durationWeeks * weeklyHours);
        double planningBudget = round1(availableHours * CAPACITY_PLANNING_BUFFER);
        double weeklyCapacity = round1(weeklyHours * CAPACITY_PLANNING_BUFFER);

        // 1. Fetch prerequisites & learning profiles
        Map<String, Set<String>> prereqMap = loadActivePrerequisiteMap();

        // 2. Extract and model actionable gaps
        List<PlannedGap> candidateGaps = extractCandidateGaps(gapAnalysis, prereqMap);

        // 3. Topological sorting & priority ranking (explicit cycle detection)
        List<PlannedGap> sortedGaps = orderGapsByPrerequisitesAndPriority(candidateGaps);

        // 4. Capacity-constrained task creation and week scheduling
        double[] weekLoad = new double[durationWeeks + 1];
        List<RoadmapMilestoneResponse> scheduledMilestones = new ArrayList<>();
        List<RoadmapDeferredGapResponse> deferredGaps = new ArrayList<>();
        double accumulatedHours = 0.0;
        int currentWeekPointer = 1;

        double maxTaskHours = Math.min(weeklyCapacity, 3.5);
        if (weeklyCapacity <= 3.5) {
            maxTaskHours = Math.min(weeklyCapacity, 2.0);
        }

        for (PlannedGap gap : sortedGaps) {
            List<RoadmapTaskResponse> candidateTasks = buildTasksForGap(gap, maxTaskHours);
            double gapTotalHours = round1(candidateTasks.stream().mapToDouble(RoadmapTaskResponse::getEstimatedHours).sum());

            // Check if gap exceeds overall planning budget
            if (round1(accumulatedHours + gapTotalHours) > planningBudget) {
                deferredGaps.add(RoadmapDeferredGapResponse.builder()
                        .skillId(gap.getSkillId())
                        .skillName(gap.getSkillName())
                        .currentLevel(gap.getCurrentLevel())
                        .requiredLevel(gap.getRequiredLevel())
                        .priority(gap.getPriority())
                        .estimatedHours(gapTotalHours)
                        .reason(String.format("Exceeds %d-month planning budget (%.1f hrs)", durationMonths, planningBudget))
                        .build());
                continue;
            }

            // Test schedule tasks into weeks with weekly capacity constraint
            double[] trialWeekLoad = Arrays.copyOf(weekLoad, weekLoad.length);
            int trialWeek = currentWeekPointer;
            boolean canFit = true;

            for (RoadmapTaskResponse task : candidateTasks) {
                int placedWeek = -1;
                for (int w = trialWeek; w <= durationWeeks; w++) {
                    if (round1(trialWeekLoad[w] + task.getEstimatedHours()) <= weeklyCapacity) {
                        placedWeek = w;
                        break;
                    }
                }
                if (placedWeek == -1 || placedWeek > durationWeeks) {
                    canFit = false;
                    break;
                }
                trialWeekLoad[placedWeek] = round1(trialWeekLoad[placedWeek] + task.getEstimatedHours());
                task.setPlannedWeek(placedWeek);
                trialWeek = placedWeek;
            }

            if (!canFit) {
                deferredGaps.add(RoadmapDeferredGapResponse.builder()
                        .skillId(gap.getSkillId())
                        .skillName(gap.getSkillName())
                        .currentLevel(gap.getCurrentLevel())
                        .requiredLevel(gap.getRequiredLevel())
                        .priority(gap.getPriority())
                        .estimatedHours(gapTotalHours)
                        .reason(String.format("Cannot fit within %d weeks without exceeding weekly planned capacity (%.1f hrs/wk)",
                                durationWeeks, weeklyCapacity))
                        .build());
                continue;
            }

            // Commit scheduling
            weekLoad = trialWeekLoad;
            accumulatedHours = round1(accumulatedHours + gapTotalHours);
            currentWeekPointer = candidateTasks.get(candidateTasks.size() - 1).getPlannedWeek();

            int mStartWeek = candidateTasks.stream().mapToInt(RoadmapTaskResponse::getPlannedWeek).min().orElse(1);
            int mEndWeek = candidateTasks.stream().mapToInt(RoadmapTaskResponse::getPlannedWeek).max().orElse(1);

            String milestoneTitle = String.format("Master %s Capability (Target Level %d)", gap.getSkillName(), gap.getRequiredLevel());
            String milestoneDesc = String.format("Bridge capability gap in %s from %s to required Level %d for %s.",
                    gap.getSkillName(),
                    gap.isUnassessed() ? "unassessed baseline" : "current Level " + gap.getCurrentLevel(),
                    gap.getRequiredLevel(),
                    career.getTitle());

            scheduledMilestones.add(RoadmapMilestoneResponse.builder()
                    .skillId(gap.getSkillId())
                    .skillName(gap.getSkillName())
                    .title(milestoneTitle)
                    .description(milestoneDesc)
                    .targetLevel(gap.getRequiredLevel())
                    .priority(gap.getPriority())
                    .estimatedHours(gapTotalHours)
                    .completedHours(0.0)
                    .startWeek(mStartWeek)
                    .endWeek(mEndWeek)
                    .status("NOT_STARTED")
                    .completionPercentage(0)
                    .tasksCount(candidateTasks.size())
                    .completedTasksCount(0)
                    .tasks(candidateTasks)
                    .build());
        }

        // If no gaps or all at benchmark, provide a benchmark validation capstone that respects weekly capacity
        if (scheduledMilestones.isEmpty()) {
            scheduledMilestones.add(createBenchmarkCapstoneMilestone(career, durationWeeks, weeklyCapacity, planningBudget));
        }

        // 5. Build dynamic phases grouping scheduled milestones
        int phaseCount = durationMonths == 3 ? 3 : (durationMonths == 6 ? 4 : 5);
        List<RoadmapPhaseResponse> phases = partitionMilestonesIntoPhases(career, scheduledMilestones, durationWeeks, phaseCount);

        // 6. Derive authoritative totals
        double totalPlannedHours = round1(phases.stream().mapToDouble(RoadmapPhaseResponse::getEstimatedHours).sum());
        double weeklyPlannedHours = round1(weekLoad[1]);
        int weeklyUtilization = (int) Math.round((weeklyPlannedHours / weeklyCapacity) * 100);

        LocalDate startDate = LocalDate.now();
        LocalDate expectedEndDate = startDate.plusWeeks(durationWeeks);

        int totalMilestones = phases.stream().mapToInt(p -> p.getMilestones().size()).sum();
        int totalTasks = phases.stream().flatMap(p -> p.getMilestones().stream()).mapToInt(m -> m.getTasks().size()).sum();

        // 7. Create deterministic gap snapshot and fingerprint for stale tracking
        String snapshotJson = createGapSnapshot(career.getId(), durationMonths, weeklyHours, candidateGaps);
        String gapFingerprint = calculateGapFingerprint(career.getId(), durationMonths, weeklyHours, candidateGaps);

        // 8. Derive initial Current Focus and Next Best Action
        RoadmapTaskResponse firstTask = phases.isEmpty() || phases.get(0).getMilestones().isEmpty() || phases.get(0).getMilestones().get(0).getTasks().isEmpty()
                ? null
                : phases.get(0).getMilestones().get(0).getTasks().get(0);
        RoadmapMilestoneResponse firstMilestone = phases.isEmpty() || phases.get(0).getMilestones().isEmpty()
                ? null
                : phases.get(0).getMilestones().get(0);

        RoadmapCurrentFocusResponse initialFocus = null;
        RoadmapNextActionResponse initialNextAction = null;
        if (firstTask != null && firstMilestone != null) {
            String whyItMatters;
            PlannedGap topGap = sortedGaps.isEmpty() ? null : sortedGaps.get(0);
            if (topGap != null && topGap.isBlocker() && topGap.getUnblockedSkills() != null && !topGap.getUnblockedSkills().isEmpty()) {
                whyItMatters = String.format("Foundational prerequisite for %s. Blocks multiple target-career requirements.",
                        String.join(", ", topGap.getUnblockedSkills()));
            } else if (topGap != null && "CRITICAL".equalsIgnoreCase(topGap.getPriority())) {
                whyItMatters = "Critical essential requirement with direct impact on core career readiness.";
            } else if (topGap != null && topGap.getFocusReason() != null) {
                whyItMatters = topGap.getFocusReason();
            } else {
                whyItMatters = "Initial priority milestone to establish practical competence for " + career.getTitle() + ".";
            }

            initialFocus = RoadmapCurrentFocusResponse.builder()
                    .taskId(firstTask.getId())
                    .taskTitle(firstTask.getTitle())
                    .taskType(firstTask.getTaskType())
                    .milestoneId(firstMilestone.getId())
                    .milestoneTitle(firstMilestone.getTitle())
                    .skillId(firstMilestone.getSkillId())
                    .skillName(firstMilestone.getSkillName())
                    .plannedWeek(firstTask.getPlannedWeek())
                    .estimatedHours(firstTask.getEstimatedHours())
                    .whyThisMatters(whyItMatters)
                    .unblocksSkills(topGap != null && topGap.getUnblockedSkills() != null ? topGap.getUnblockedSkills() : Collections.emptyList())
                    .status("NOT_STARTED")
                    .build();

            initialNextAction = RoadmapNextActionResponse.builder()
                    .actionType(firstTask.getTaskType().equals("ASSESS") ? "ASSESS_SKILL" : "START_TASK")
                    .title("Start: " + firstTask.getTitle())
                    .description(String.format("Begin Week 1 focus: %s (~%.1f hrs)", firstTask.getTitle(), firstTask.getEstimatedHours()))
                    .targetTaskId(firstTask.getId())
                    .targetSkillId(firstMilestone.getSkillId())
                    .build();
        }

        return CareerRoadmapResponse.builder()
                .careerId(career.getId())
                .careerTitle(career.getTitle())
                .careerCategory(career.getCategory())
                .durationMonths(durationMonths)
                .durationWeeks(durationWeeks)
                .weeklyHours(weeklyHours)
                .availableHours(availableHours)
                .planningBudgetHours(planningBudget)
                .weeklyCapacityHours(weeklyCapacity)
                .weeklyPlannedHours(weeklyPlannedHours)
                .weeklyUtilization(weeklyUtilization)
                .plannedHours(totalPlannedHours)
                .completedHours(0.0)
                .remainingHours(totalPlannedHours)
                .startDate(startDate)
                .expectedEndDate(expectedEndDate)
                .status("ACTIVE")
                .adaptiveStatus("ON_TRACK")
                .gapFingerprint(gapFingerprint)
                .currentFocus(initialFocus)
                .nextBestAction(initialNextAction)
                .algorithmVersion(ALGORITHM_VERSION)
                .isStale(false)
                .staleReason(null)
                .onTrackStatus("ON_TRACK")
                .onTrackMessage(String.format("Roadmap initialized. Plan allocates %.1f hours over %d weeks (%.1f hrs/week with 15%% buffer).",
                        totalPlannedHours, durationWeeks, weeklyCapacity))
                .currentCalendarWeek(1)
                .progressPercentage(0)
                .totalMilestonesCount(totalMilestones)
                .completedMilestonesCount(0)
                .totalTasksCount(totalTasks)
                .completedTasksCount(0)
                .deferredGapsCount(deferredGaps.size())
                .deferredGaps(deferredGaps)
                .phases(phases)
                .recentActivity(new ArrayList<>())
                .overallTimeline(durationMonths + " Months Roadmap")
                .overallReadiness(gapAnalysis.getOverallReadiness() != null ? gapAnalysis.getOverallReadiness() : 0)
                .aiExplanation(null)
                .build();
    }

    private List<PlannedGap> extractCandidateGaps(
            SkillGapAnalysisResponse gapAnalysis,
            Map<String, Set<String>> prereqMap) {

        List<PlannedGap> gaps = new ArrayList<>();
        if (gapAnalysis == null) {
            return gaps;
        }

        // Map Focus-First items from Phase 6
        Map<String, Integer> focusFirstRankMap = new HashMap<>();
        Map<String, FocusFirstItemResponse> focusFirstItemMap = new HashMap<>();
        if (gapAnalysis.getFocusFirst() != null) {
            for (int i = 0; i < gapAnalysis.getFocusFirst().size(); i++) {
                FocusFirstItemResponse ffi = gapAnalysis.getFocusFirst().get(i);
                focusFirstRankMap.put(ffi.getSkillId(), i);
                focusFirstItemMap.put(ffi.getSkillId(), ffi);
            }
        }

        // 1. Primary diagnostic source: Phase 6 requirements
        if (gapAnalysis.getRequirements() != null && !gapAnalysis.getRequirements().isEmpty()) {
            for (SkillRequirementGapResponse req : gapAnalysis.getRequirements()) {
                boolean isUnassessed = req.getCurrentLevel() == null;
                int curLevel = req.getCurrentLevel() != null ? req.getCurrentLevel() : 0;
                int reqLevel = req.getRequiredLevel() != null ? req.getRequiredLevel() : 3;

                // Exclude at-benchmark requirements
                if (!isUnassessed && curLevel >= reqLevel) {
                    continue;
                }

                int levelGap = req.getGap() != null ? req.getGap() : (isUnassessed ? Math.max(1, reqLevel) : Math.max(1, reqLevel - curLevel));
                String priority = req.getPriority() != null ? req.getPriority().toUpperCase() : "MEDIUM";
                int priorityRank = switch (priority) {
                    case "CRITICAL" -> 1;
                    case "HIGH" -> 2;
                    case "MEDIUM" -> 3;
                    default -> 4;
                };

                int ffRank = focusFirstRankMap.getOrDefault(req.getSkillId(), 999);
                FocusFirstItemResponse ffi = focusFirstItemMap.get(req.getSkillId());

                boolean isBlocker = (req.getDependencyStatus() != null && req.getDependencyStatus().contains("BLOCKS"))
                        || (req.getUnblockedSkills() != null && !req.getUnblockedSkills().isEmpty());

                List<String> unblocked = req.getUnblockedSkills() != null ? req.getUnblockedSkills() : Collections.emptyList();
                if (unblocked.isEmpty() && ffi != null && ffi.getUnblockedSkills() != null) {
                    unblocked = ffi.getUnblockedSkills();
                }

                Set<String> prereqs = new LinkedHashSet<>(prereqMap.getOrDefault(req.getSkillId(), Collections.emptySet()));
                if (req.getMissingPrerequisites() != null) {
                    prereqs.addAll(req.getMissingPrerequisites());
                }

                var profileOpt = learningProfileRepository != null
                        ? learningProfileRepository.findBySkillIdAndIsActiveTrue(req.getSkillId())
                        : Optional.<SkillLearningProfile>empty();
                int hoursPerLevel = profileOpt.map(SkillLearningProfile::getEstimatedHoursPerLevel).orElse(12);
                int validationHours = profileOpt.map(SkillLearningProfile::getValidationHours).orElse(4);
                String difficulty = profileOpt.map(SkillLearningProfile::getDifficulty).orElse("INTERMEDIATE");

                double estimatedEffort = round1((levelGap * hoursPerLevel) + validationHours);

                gaps.add(PlannedGap.builder()
                        .skillId(req.getSkillId())
                        .skillName(req.getSkillName())
                        .category(req.getCategoryName())
                        .currentLevel(req.getCurrentLevel())
                        .requiredLevel(reqLevel)
                        .levelGap(levelGap)
                        .isUnassessed(isUnassessed)
                        .isEssential(Boolean.TRUE.equals(req.getIsEssential()))
                        .priority(priority)
                        .priorityRank(priorityRank)
                        .focusFirstRank(ffRank)
                        .isBlocker(isBlocker)
                        .unblockedSkills(unblocked)
                        .estimatedEffort(estimatedEffort)
                        .difficulty(difficulty)
                        .prerequisites(prereqs)
                        .focusReason(ffi != null ? ffi.getFocusReason() : req.getWhyItMatters())
                        .build());
            }
            return gaps;
        }

        // 2. Fallback source: legacy missingSkills
        if (gapAnalysis.getMissingSkills() != null && !gapAnalysis.getMissingSkills().isEmpty()) {
            for (SkillGapItemResponse item : gapAnalysis.getMissingSkills()) {
                boolean isUnassessed = item.getCurrentLevel() == null;
                int curLevel = item.getCurrentLevel() != null ? item.getCurrentLevel() : 0;
                int reqLevel = item.getRequiredLevel() != null ? item.getRequiredLevel() : 3;

                // Exclude at-benchmark items
                if (!isUnassessed && curLevel >= reqLevel) {
                    continue;
                }

                int levelGap = isUnassessed ? Math.max(1, reqLevel) : Math.max(1, reqLevel - curLevel);
                String priority = item.getSeverity() != null ? item.getSeverity().toUpperCase() : "MEDIUM";
                int priorityRank = switch (priority) {
                    case "CRITICAL" -> 1;
                    case "HIGH" -> 2;
                    case "MEDIUM" -> 3;
                    default -> 4;
                };

                var profileOpt = learningProfileRepository != null
                        ? learningProfileRepository.findBySkillIdAndIsActiveTrue(item.getSkillId())
                        : Optional.<SkillLearningProfile>empty();
                int hoursPerLevel = profileOpt.map(SkillLearningProfile::getEstimatedHoursPerLevel).orElse(12);
                int validationHours = profileOpt.map(SkillLearningProfile::getValidationHours).orElse(4);
                String difficulty = profileOpt.map(SkillLearningProfile::getDifficulty).orElse("INTERMEDIATE");

                double estimatedEffort = round1((levelGap * hoursPerLevel) + validationHours);
                Set<String> prereqs = prereqMap.getOrDefault(item.getSkillId(), Collections.emptySet());

                gaps.add(PlannedGap.builder()
                        .skillId(item.getSkillId())
                        .skillName(item.getSkillName())
                        .category(item.getCategory())
                        .currentLevel(item.getCurrentLevel())
                        .requiredLevel(reqLevel)
                        .levelGap(levelGap)
                        .isUnassessed(isUnassessed)
                        .isEssential(priorityRank <= 2)
                        .priority(priority)
                        .priorityRank(priorityRank)
                        .focusFirstRank(999)
                        .isBlocker(false)
                        .unblockedSkills(Collections.emptyList())
                        .estimatedEffort(estimatedEffort)
                        .difficulty(difficulty)
                        .prerequisites(new LinkedHashSet<>(prereqs))
                        .build());
            }
        }

        return gaps;
    }

    private List<PlannedGap> orderGapsByPrerequisitesAndPriority(List<PlannedGap> gaps) {
        if (gaps.isEmpty()) return gaps;

        Map<String, PlannedGap> byId = new LinkedHashMap<>();
        for (PlannedGap g : gaps) {
            byId.put(g.getSkillId(), g);
        }
        Set<String> gapSkillIds = byId.keySet();

        // Build adjacency (prereq -> dependents) and in-degree restricted to candidate gaps
        Map<String, Set<String>> dependents = new HashMap<>();
        Map<String, Integer> inDegree = new HashMap<>();
        for (String id : gapSkillIds) {
            inDegree.put(id, 0);
            dependents.put(id, new LinkedHashSet<>());
        }
        for (PlannedGap g : gaps) {
            for (String prereqId : g.getPrerequisites()) {
                if (gapSkillIds.contains(prereqId) && !prereqId.equals(g.getSkillId())) {
                    if (dependents.get(prereqId).add(g.getSkillId())) {
                        inDegree.put(g.getSkillId(), inDegree.get(g.getSkillId()) + 1);
                    }
                } else if (prereqId.equals(g.getSkillId())) {
                    throw new IllegalStateException(
                            "Prerequisite cycle detected: skill '" + g.getSkillId() + "' references itself as a prerequisite.");
                }
            }
        }

        Comparator<PlannedGap> priorityOrder = (a, b) -> {
            if (a.isBlocker() != b.isBlocker()) {
                return a.isBlocker() ? -1 : 1;
            }
            if (a.getFocusFirstRank() != b.getFocusFirstRank()) {
                return Integer.compare(a.getFocusFirstRank(), b.getFocusFirstRank());
            }
            if (a.getPriorityRank() != b.getPriorityRank()) {
                return Integer.compare(a.getPriorityRank(), b.getPriorityRank());
            }
            if (a.isEssential() != b.isEssential()) {
                return a.isEssential() ? -1 : 1;
            }
            if (a.getLevelGap() != b.getLevelGap()) {
                return Integer.compare(b.getLevelGap(), a.getLevelGap());
            }
            int nameCmp = a.getSkillName().compareToIgnoreCase(b.getSkillName());
            if (nameCmp != 0) return nameCmp;
            return a.getSkillId().compareTo(b.getSkillId());
        };

        PriorityQueue<PlannedGap> ready = new PriorityQueue<>(priorityOrder);
        for (PlannedGap g : gaps) {
            if (inDegree.get(g.getSkillId()) == 0) {
                ready.add(g);
            }
        }

        List<PlannedGap> result = new ArrayList<>(gaps.size());
        while (!ready.isEmpty()) {
            PlannedGap current = ready.poll();
            result.add(current);
            for (String depId : dependents.get(current.getSkillId())) {
                int updated = inDegree.get(depId) - 1;
                inDegree.put(depId, updated);
                if (updated == 0) {
                    ready.add(byId.get(depId));
                }
            }
        }

        if (result.size() < gaps.size()) {
            List<String> cycleSkills = inDegree.entrySet().stream()
                    .filter(e -> e.getValue() > 0)
                    .map(Map.Entry::getKey)
                    .sorted()
                    .toList();
            List<String> cycleEdges = new ArrayList<>();
            for (String sid : cycleSkills) {
                for (String prereqId : byId.get(sid).getPrerequisites()) {
                    if (cycleSkills.contains(prereqId)) {
                        cycleEdges.add(prereqId + " -> " + sid);
                    }
                }
            }
            Collections.sort(cycleEdges);
            throw new IllegalStateException(
                    "Prerequisite cycle detected in active skill graph. Affected skills: " + cycleSkills
                            + "; edges: " + cycleEdges + ". Resolve the dependency cycle before generating a roadmap.");
        }

        return result;
    }

    private List<RoadmapTaskResponse> buildTasksForGap(PlannedGap gap, double maxTaskHours) {
        return buildTasksForGap(gap, maxTaskHours, null);
    }

    private List<RoadmapTaskResponse> buildTasksForGap(
            PlannedGap gap,
            double maxTaskHours,
            RoadmapPersonalizationPlanner.TaskMix mix) {
        List<RoadmapTaskResponse> tasks = new ArrayList<>();
        double totalHours = gap.getEstimatedEffort();

        double learnRatio = mix != null ? mix.learnRatio() : 0.25;
        double practiceRatio = mix != null ? mix.practiceRatio() : 0.25;
        double buildRatio = mix != null ? mix.buildRatio() : 0.35;

        double learnTotal = Math.max(1.0, round1(totalHours * learnRatio));
        double practiceTotal = Math.max(1.0, round1(totalHours * practiceRatio));
        double buildTotal = Math.max(1.0, round1(totalHours * buildRatio));
        double reviewTotal = round1(totalHours - (learnTotal + practiceTotal + buildTotal));
        if (reviewTotal < 1.0) reviewTotal = 1.0;

        int order = 1;

        // 1. LEARN Tasks (split into actionable modules <= maxTaskHours)
        List<Double> learnChunks = splitHoursIntoChunks(learnTotal, maxTaskHours, 1.5);
        for (int i = 0; i < learnChunks.size(); i++) {
            String title = gap.isUnassessed() && i == 0
                    ? "Baseline Diagnostic & Review: " + gap.getSkillName()
                    : (learnChunks.size() == 1
                        ? "Core Principles & Architecture Patterns: " + gap.getSkillName()
                        : String.format("Architecture Patterns (Part %d): %s", i + 1, gap.getSkillName()));
            String desc = gap.isUnassessed() && i == 0
                    ? "Audit current knowledge of " + gap.getSkillName() + " against target Level " + gap.getRequiredLevel() + " and study foundational theory."
                    : "Deep dive into design paradigms, advanced syntax, and industry best practices for " + gap.getSkillName() + ".";

            tasks.add(RoadmapTaskResponse.builder()
                    .taskOrder(order++)
                    .taskType("LEARN")
                    .title(title)
                    .description(desc)
                    .estimatedHours(learnChunks.get(i))
                    .status("NOT_STARTED")
                    .sourceRequirementSkillId(gap.getSkillId())
                    .learningOutcome(buildLearningOutcome("LEARN", gap))
                    .effortProvenance(gap.getEffortProvenance())
                    .build());
        }

        // 2. PRACTICE Tasks (split into focused drills <= maxTaskHours)
        List<Double> practiceChunks = splitHoursIntoChunks(practiceTotal, maxTaskHours, 1.5);
        for (int i = 0; i < practiceChunks.size(); i++) {
            String title = practiceChunks.size() == 1
                    ? "Focused Implementation Drills: " + gap.getSkillName()
                    : String.format("Implementation Drills (Part %d): %s", i + 1, gap.getSkillName());

            tasks.add(RoadmapTaskResponse.builder()
                    .taskOrder(order++)
                    .taskType("PRACTICE")
                    .title(title)
                    .description("Complete hands-on technical exercises, algorithms, and modular coding katas implementing " + gap.getSkillName() + ".")
                    .estimatedHours(practiceChunks.get(i))
                    .status("NOT_STARTED")
                    .sourceRequirementSkillId(gap.getSkillId())
                    .learningOutcome(buildLearningOutcome("PRACTICE", gap))
                    .effortProvenance(gap.getEffortProvenance())
                    .build());
        }

        // 3. BUILD Tasks (split into modular project deliverables <= maxTaskHours)
        List<Double> buildChunks = splitHoursIntoChunks(buildTotal, maxTaskHours, 2.0);
        for (int i = 0; i < buildChunks.size(); i++) {
            String title = buildChunks.size() == 1
                    ? "Hands-On Project Module: " + gap.getSkillName()
                    : String.format("Hands-On Project Module (Part %d): %s", i + 1, gap.getSkillName());

            tasks.add(RoadmapTaskResponse.builder()
                    .taskOrder(order++)
                    .taskType("BUILD")
                    .title(title)
                    .description("Build a realistic standalone module or micro-project applying " + gap.getSkillName() + " to production requirements.")
                    .estimatedHours(buildChunks.get(i))
                    .status("NOT_STARTED")
                    .sourceRequirementSkillId(gap.getSkillId())
                    .learningOutcome(buildLearningOutcome("BUILD", gap))
                    .effortProvenance(gap.getEffortProvenance())
                    .build());
        }

        // 4. REVIEW Tasks (split into checkpoints <= maxTaskHours; never auto-grants Phase 3 evidence)
        List<Double> reviewChunks = splitHoursIntoChunks(reviewTotal, maxTaskHours, 1.0);
        for (int i = 0; i < reviewChunks.size(); i++) {
            String title = reviewChunks.size() == 1
                    ? "Competency Review & Evidence Check: " + gap.getSkillName()
                    : String.format("Competency Review (Part %d): %s", i + 1, gap.getSkillName());
            tasks.add(RoadmapTaskResponse.builder()
                    .taskOrder(order++)
                    .taskType("REVIEW")
                    .title(title)
                    .description("Review your work against target Level " + gap.getRequiredLevel() + " expectations for " + gap.getSkillName() + ". Submit explicit evidence in Your Skills when ready to update readiness.")
                    .estimatedHours(reviewChunks.get(i))
                    .status("NOT_STARTED")
                    .sourceRequirementSkillId(gap.getSkillId())
                    .learningOutcome(buildLearningOutcome("REVIEW", gap))
                    .effortProvenance(gap.getEffortProvenance())
                    .build());
        }

        return tasks;
    }

    private String buildLearningOutcome(String taskType, PlannedGap gap) {
        String name = gap.getSkillName();
        int target = gap.getRequiredLevel();
        return switch (taskType) {
            case "LEARN" -> String.format("Explain core %s concepts aligned with target Level %d expectations.", name, target);
            case "PRACTICE" -> String.format("Solve structured %s exercises accurately without step-by-step hints.", name);
            case "BUILD" -> String.format("Produce a working %s artifact suitable for review (submit separately as skill evidence when ready).", name);
            case "REVIEW" -> String.format("Self-check readiness against Level %d criteria for %s and decide whether to submit Phase 3 evidence.", target, name);
            default -> String.format("Build practical capability in %s toward Level %d.", name, target);
        };
    }

    private List<Double> splitHoursIntoChunks(double total, double maxChunk, double preferredMin) {
        List<Double> chunks = new ArrayList<>();
        if (total <= maxChunk) {
            chunks.add(round1(total));
            return chunks;
        }

        double remaining = total;
        while (remaining > 0.0) {
            if (remaining <= maxChunk) {
                chunks.add(round1(remaining));
                break;
            }
            double take = Math.min(maxChunk, Math.max(preferredMin, round1(remaining / 2.0)));
            if (remaining - take < preferredMin) {
                take = round1(remaining / 2.0);
            }
            chunks.add(take);
            remaining = round1(remaining - take);
        }
        return chunks;
    }

    private List<RoadmapPhaseResponse> partitionMilestonesIntoPhases(
            Career career,
            List<RoadmapMilestoneResponse> milestones,
            int durationWeeks,
            int targetPhaseCount) {

        List<RoadmapPhaseResponse> phases = new ArrayList<>();
        if (milestones.isEmpty()) return phases;

        int phaseCount = Math.min(targetPhaseCount, milestones.size());
        int milestonesPerPhase = (int) Math.ceil((double) milestones.size() / phaseCount);

        for (int pIdx = 0; pIdx < phaseCount; pIdx++) {
            int startIdx = pIdx * milestonesPerPhase;
            if (startIdx >= milestones.size()) break;
            int endIdx = Math.min(milestones.size(), startIdx + milestonesPerPhase);

            List<RoadmapMilestoneResponse> phaseMs = milestones.subList(startIdx, endIdx);
            int pStartWeek = phaseMs.stream().mapToInt(RoadmapMilestoneResponse::getStartWeek).min().orElse(1);
            int pEndWeek = phaseMs.stream().mapToInt(RoadmapMilestoneResponse::getEndWeek).max().orElse(durationWeeks);
            double phaseHours = round1(phaseMs.stream().mapToDouble(RoadmapMilestoneResponse::getEstimatedHours).sum());

            String phaseTitle = derivePhaseTitleFromMilestones(phaseMs, pIdx, phaseCount);
            String phaseObjective = String.format("Develop concrete competence across %s to satisfy core benchmark expectations for %s.",
                    phaseMs.stream().map(RoadmapMilestoneResponse::getSkillName).filter(Objects::nonNull).collect(Collectors.joining(", ")),
                    career.getTitle());

            phases.add(RoadmapPhaseResponse.builder()
                    .phaseOrder(pIdx + 1)
                    .title(phaseTitle)
                    .objective(phaseObjective)
                    .startWeek(pStartWeek)
                    .endWeek(pEndWeek)
                    .status("NOT_STARTED")
                    .completionPercentage(0)
                    .estimatedHours(phaseHours)
                    .completedHours(0.0)
                    .milestones(phaseMs)
                    .build());
        }

        return phases;
    }

    private String derivePhaseTitleFromMilestones(List<RoadmapMilestoneResponse> milestones, int phaseIndex, int totalPhases) {
        List<String> names = milestones.stream().map(RoadmapMilestoneResponse::getSkillName).filter(Objects::nonNull).toList();
        if (names.isEmpty()) return "Capstone & Benchmark Certification";

        if (phaseIndex == 0) {
            if (names.size() == 1) return "Foundations: " + names.get(0);
            if (names.size() == 2) return "Foundations: " + names.get(0) + " & " + names.get(1);
            return "Foundations: " + names.get(0) + " & Core Systems";
        }
        if (phaseIndex == totalPhases - 1) {
            return "Advanced Implementation & System Mastery";
        }
        if (names.size() == 1) return "Capability Build: " + names.get(0);
        if (names.size() == 2) return "Capability Build: " + names.get(0) + " & " + names.get(1);
        return "Core Capability: " + names.get(0) + ", " + names.get(1) + " & Applied Modules";
    }

    private RoadmapMilestoneResponse createBenchmarkCapstoneMilestone(
            Career career,
            int durationWeeks,
            double weeklyCapacity,
            double planningBudget) {

        double taskHours = Math.min(weeklyCapacity, 3.0);
        List<RoadmapTaskResponse> tasks = List.of(
                RoadmapTaskResponse.builder()
                        .taskOrder(1)
                        .taskType("BUILD")
                        .title("End-to-End Capstone Project for " + career.getTitle())
                        .description("Architect and implement a comprehensive production-grade project demonstrating mastery across all required skills.")
                        .estimatedHours(taskHours)
                        .plannedWeek(1)
                        .status("NOT_STARTED")
                        .build(),
                RoadmapTaskResponse.builder()
                        .taskOrder(2)
                        .taskType("VALIDATE")
                        .title("Benchmark Assessment & Artifact Verification")
                        .description("Conduct final competency verification, document system design, and package artifacts for career transition.")
                        .estimatedHours(taskHours)
                        .plannedWeek(Math.min(2, durationWeeks))
                        .status("NOT_STARTED")
                        .build()
        );

        double totalHours = round1(tasks.stream().mapToDouble(RoadmapTaskResponse::getEstimatedHours).sum());

        return RoadmapMilestoneResponse.builder()
                .title("Capstone Portfolio & Benchmark Certification")
                .description("Synthesize skills into an end-to-end portfolio proof demonstrating career readiness for " + career.getTitle() + ".")
                .targetLevel(5)
                .priority("HIGH")
                .estimatedHours(totalHours)
                .completedHours(0.0)
                .startWeek(1)
                .endWeek(Math.min(2, durationWeeks))
                .status("NOT_STARTED")
                .completionPercentage(0)
                .tasksCount(tasks.size())
                .completedTasksCount(0)
                .tasks(tasks)
                .build();
    }

    private String createGapSnapshot(String careerId, int durationMonths, int weeklyHours, List<PlannedGap> gaps) {
        try {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("careerId", careerId);
            snapshot.put("durationMonths", durationMonths);
            snapshot.put("weeklyHours", weeklyHours);
            snapshot.put("gapCount", gaps.size());
            List<Map<String, Object>> list = new ArrayList<>();
            for (PlannedGap g : gaps) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("skillId", g.getSkillId());
                item.put("currentLevel", g.getCurrentLevel());
                item.put("requiredLevel", g.getRequiredLevel());
                item.put("priority", g.getPriority());
                list.add(item);
            }
            snapshot.put("gaps", list);
            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception e) {
            return "{\"careerId\":\"" + careerId + "\",\"durationMonths\":" + durationMonths + ",\"weeklyHours\":" + weeklyHours + ",\"gapCount\":" + gaps.size() + "}";
        }
    }

    public static String calculateGapFingerprint(String careerId, int durationMonths, int weeklyHours, List<PlannedGap> gaps) {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append(careerId).append("|").append(durationMonths).append("|").append(weeklyHours).append("|");
            List<PlannedGap> sorted = new ArrayList<>(gaps);
            sorted.sort(Comparator.comparing(PlannedGap::getSkillId));
            for (PlannedGap g : sorted) {
                sb.append(g.getSkillId()).append(":")
                        .append(g.getCurrentLevel()).append(":")
                        .append(g.getRequiredLevel()).append(":")
                        .append(g.getPriority()).append(";");
            }
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            return UUID.randomUUID().toString();
        }
    }

    public static String calculateGapFingerprint(String careerId, int durationMonths, int weeklyHours, SkillGapAnalysisResponse gapAnalysis) {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append(careerId).append("|").append(durationMonths).append("|").append(weeklyHours).append("|");
            if (gapAnalysis != null && gapAnalysis.getRequirements() != null) {
                var sorted = new ArrayList<>(gapAnalysis.getRequirements());
                sorted.sort(Comparator.comparing(SkillRequirementGapResponse::getSkillId));
                for (var r : sorted) {
                    sb.append(r.getSkillId()).append(":")
                            .append(r.getCurrentLevel() != null ? r.getCurrentLevel() : 0).append(":")
                            .append(r.getRequiredLevel()).append(":")
                            .append(r.getPriority() != null ? r.getPriority() : "MEDIUM").append(";");
                }
            } else if (gapAnalysis != null && gapAnalysis.getMissingSkills() != null) {
                var sorted = new ArrayList<>(gapAnalysis.getMissingSkills());
                sorted.sort(Comparator.comparing(SkillGapItemResponse::getSkillId));
                for (var r : sorted) {
                    sb.append(r.getSkillId()).append(":")
                            .append(r.getCurrentLevel() != null ? r.getCurrentLevel() : 0).append(":")
                            .append(r.getRequiredLevel()).append(":")
                            .append(r.getSeverity() != null ? r.getSeverity() : "MEDIUM").append(";");
                }
            }
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            return "fingerprint-" + UUID.randomUUID();
        }
    }

    public static String calculateGapFingerprint(SkillGapAnalysisResponse gapAnalysis) {
        String careerId = gapAnalysis != null && gapAnalysis.getCareer() != null ? gapAnalysis.getCareer().getId() : "";
        return calculateGapFingerprint(careerId, 0, 0, gapAnalysis);
    }
}
