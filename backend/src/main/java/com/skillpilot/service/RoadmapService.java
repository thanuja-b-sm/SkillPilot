package com.skillpilot.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.config.RoadmapProperties;
import com.skillpilot.dto.guidance.Phase4Dtos.TargetGapAnalysisDto;
import com.skillpilot.dto.request.MilestoneProgressUpdateRequest;
import com.skillpilot.dto.request.RoadmapGenerateRequest;
import com.skillpilot.dto.request.RoadmapPreferencesRequest;
import com.skillpilot.dto.request.TaskCompletionRequest;
import com.skillpilot.dto.request.TaskDeferRequest;
import com.skillpilot.dto.request.TaskMoveRequest;
import com.skillpilot.dto.request.TaskNoteRequest;
import com.skillpilot.dto.request.TaskSkipRequest;
import com.skillpilot.dto.response.*;
import com.skillpilot.entity.*;
import com.skillpilot.entity.guidance.Phase4GuidanceEvaluation;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.ForbiddenException;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.*;
import com.skillpilot.repository.guidance.Phase4GuidanceEvaluationRepository;
import com.skillpilot.service.guidance.CareerReadinessEngine;
import com.skillpilot.service.guidance.Phase4GuidanceEvaluationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class RoadmapService {

    private final UserTargetCareerRepository userTargetCareerRepository;
    private final RoadmapRepository roadmapRepository;
    private final RoadmapPhaseRepository roadmapPhaseRepository;
    private final RoadmapMilestoneRepository roadmapMilestoneRepository;
    private final RoadmapTaskRepository roadmapTaskRepository;
    private final RoadmapActivityRepository roadmapActivityRepository;
    private final UserRepository userRepository;
    private final SkillRepository skillRepository;
    private final Phase4GuidanceEvaluationService phase4GuidanceEvaluationService;
    private final Phase4GuidanceEvaluationRepository phase4GuidanceEvaluationRepository;
    private final RoadmapGenerationEngine roadmapGenerationEngine;
    private final ObjectMapper objectMapper;
    private final SkillPrerequisiteRepository prerequisiteRepository;
    private final RoadmapProperties roadmapProperties;
    @Autowired(required = false)
    private com.skillpilot.service.analytics.ProductAnalyticsService analyticsService;

    @Autowired
    public RoadmapService(
            UserTargetCareerRepository userTargetCareerRepository,
            RoadmapRepository roadmapRepository,
            RoadmapPhaseRepository roadmapPhaseRepository,
            RoadmapMilestoneRepository roadmapMilestoneRepository,
            RoadmapTaskRepository roadmapTaskRepository,
            RoadmapActivityRepository roadmapActivityRepository,
            UserRepository userRepository,
            SkillRepository skillRepository,
            Phase4GuidanceEvaluationService phase4GuidanceEvaluationService,
            Phase4GuidanceEvaluationRepository phase4GuidanceEvaluationRepository,
            RoadmapGenerationEngine roadmapGenerationEngine,
            ObjectMapper objectMapper,
            SkillPrerequisiteRepository prerequisiteRepository,
            RoadmapProperties roadmapProperties) {
        this.userTargetCareerRepository = userTargetCareerRepository;
        this.roadmapRepository = roadmapRepository;
        this.roadmapPhaseRepository = roadmapPhaseRepository;
        this.roadmapMilestoneRepository = roadmapMilestoneRepository;
        this.roadmapTaskRepository = roadmapTaskRepository;
        this.roadmapActivityRepository = roadmapActivityRepository;
        this.userRepository = userRepository;
        this.skillRepository = skillRepository;
        this.phase4GuidanceEvaluationService = phase4GuidanceEvaluationService;
        this.phase4GuidanceEvaluationRepository = phase4GuidanceEvaluationRepository;
        this.roadmapGenerationEngine = roadmapGenerationEngine;
        this.objectMapper = objectMapper;
        this.prerequisiteRepository = prerequisiteRepository;
        this.roadmapProperties = roadmapProperties != null ? roadmapProperties : new RoadmapProperties();
    }

    // Overloaded constructor for focused unit tests
    public RoadmapService(
            UserTargetCareerRepository userTargetCareerRepository,
            RoadmapRepository roadmapRepository,
            RoadmapPhaseRepository roadmapPhaseRepository,
            RoadmapMilestoneRepository roadmapMilestoneRepository,
            RoadmapTaskRepository roadmapTaskRepository,
            RoadmapActivityRepository roadmapActivityRepository,
            UserRepository userRepository,
            SkillRepository skillRepository,
            Phase4GuidanceEvaluationService phase4GuidanceEvaluationService,
            RoadmapGenerationEngine roadmapGenerationEngine,
            ObjectMapper objectMapper,
            SkillPrerequisiteRepository prerequisiteRepository) {
        this(userTargetCareerRepository, roadmapRepository, roadmapPhaseRepository,
                roadmapMilestoneRepository, roadmapTaskRepository, roadmapActivityRepository,
                userRepository, skillRepository, phase4GuidanceEvaluationService, null,
                roadmapGenerationEngine, objectMapper, prerequisiteRepository, new RoadmapProperties());
    }

    @Transactional
    public CareerRoadmapResponse generateAndPersistRoadmap(String userId, Integer durationMonths, Integer weeklyHours) {
        return generateAndPersistRoadmap(userId, durationMonths, weeklyHours, null);
    }

    @Transactional
    public CareerRoadmapResponse generateAndPersistRoadmap(
            String userId, Integer durationMonths, Integer weeklyHours, BigDecimal requestedBufferRatio) {
        return generateAndPersistRoadmap(userId, durationMonths, weeklyHours, requestedBufferRatio, null, null);
    }

    @Transactional
    public CareerRoadmapResponse generateAndPersistRoadmap(
            String userId,
            Integer durationMonths,
            Integer weeklyHours,
            BigDecimal requestedBufferRatio,
            String desiredLevel,
            String personalInstructions) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        UserTargetCareer targetCareer = userTargetCareerRepository.findByUserId(userId)
                .orElseThrow(() -> new BadRequestException("Please select your career target before generating a roadmap."));

        Career career = targetCareer.getCareer();
        if (!Boolean.TRUE.equals(career.getIsActive())) {
            throw new BadRequestException("Target career is inactive and roadmap cannot be generated.");
        }

        int duration = durationMonths != null ? durationMonths :
                (user.getPreferredRoadmapDuration() != null ? user.getPreferredRoadmapDuration() : 6);
        if (duration != 3 && duration != 6 && duration != 12) {
            throw new BadRequestException("Roadmap duration must be 3, 6, or 12 months.");
        }

        int hours = weeklyHours != null ? weeklyHours :
                (user.getWeeklyHoursAvailable() != null ? user.getWeeklyHoursAvailable() : 8);
        if (hours < 2 || hours > 60) {
            throw new BadRequestException("Weekly learning capacity must be between 2 and 60 hours.");
        }

        BigDecimal bufferRatio;
        try {
            bufferRatio = roadmapProperties.resolveValidatedBufferRatio(requestedBufferRatio);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(ex.getMessage());
        }

        // Persist user preferences
        user.setPreferredRoadmapDuration(duration);
        user.setWeeklyHoursAvailable(hours);
        userRepository.save(user);

        // Fetch authoritative Phase 4 target gap snapshot (never recalculates or creates a new evaluation)
        TargetGapAnalysisDto gapAnalysis = requirePhase4Evaluation(userId);

        // Archive any existing active roadmap and link version lineage
        Optional<Roadmap> existingActiveOpt = roadmapRepository.findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, RoadmapStatus.ACTIVE);
        Roadmap superseded = existingActiveOpt.orElse(null);
        int nextVersion = 1;
        if (superseded != null) {
            int prevVersion = superseded.getVersionNumber() != null ? superseded.getVersionNumber() : 1;
            nextVersion = prevVersion + 1;
            superseded.setStatus(RoadmapStatus.ARCHIVED);
            roadmapRepository.save(superseded);
        }

        // Run deterministic v7.0 personalized generator against Phase 4 gaps
        CareerRoadmapResponse generated;
        try {
            generated = roadmapGenerationEngine.generateRoadmapFromPhase4(
                    career, gapAnalysis, duration, hours, bufferRatio, desiredLevel, personalInstructions);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(ex.getMessage());
        }

        String prefJson = null;
        try {
            if (generated.getPreferenceSignals() != null && !generated.getPreferenceSignals().isEmpty()) {
                prefJson = objectMapper.writeValueAsString(generated.getPreferenceSignals());
            }
        } catch (Exception ignored) {}

        Phase4GuidanceEvaluation sourceEval = resolveEvaluationEntity(gapAnalysis.evaluationId());

        // Map and persist new Roadmap entity with full Phase 4 & personalization lineage
        Roadmap roadmap = Roadmap.builder()
                .id(UUID.randomUUID().toString())
                .user(user)
                .career(career)
                .durationMonths(generated.getDurationMonths())
                .durationWeeks(generated.getDurationWeeks())
                .weeklyHours(generated.getWeeklyHours())
                .weeklyCapacityHours(generated.getWeeklyCapacityHours())
                .planningBudgetHours(generated.getPlanningBudgetHours())
                .plannedHours(generated.getPlannedHours())
                .startDate(generated.getStartDate())
                .expectedEndDate(generated.getExpectedEndDate())
                .status(RoadmapStatus.ACTIVE)
                .algorithmVersion(RoadmapGenerationEngine.ALGORITHM_VERSION)
                .sourceGapSnapshot(buildPhase4GapSnapshot(career.getId(), gapAnalysis, generated.getDeferredGaps()))
                .gapFingerprint(generated.getGapFingerprint())
                .adaptiveStatus("ON_TRACK")
                .sourceEvaluation(sourceEval)
                .sourceSnapshotSha256(gapAnalysis.inputSnapshotSha256())
                .sourceConfigVersion(gapAnalysis.configVersion())
                .capacityBufferRatio(bufferRatio)
                .versionNumber(nextVersion)
                .supersedesRoadmap(superseded)
                .startingLevel(generated.getStartingLevel())
                .desiredLevel(generated.getDesiredLevel())
                .personalInstructions(generated.getPersonalInstructions())
                .structuredPreferencesJson(prefJson)
                .feasibilityStatus(generated.getFeasibilityStatus())
                .estimatedRequiredHours(generated.getEstimatedRequiredHours() != null
                        ? BigDecimal.valueOf(generated.getEstimatedRequiredHours()).setScale(1, RoundingMode.HALF_UP)
                        : null)
                .planningRationale(generated.getPlanningRationale())
                .build();

        List<RoadmapPhase> phaseEntities = new ArrayList<>();
        Map<String, Skill> skillCache = new HashMap<>();

        for (RoadmapPhaseResponse pr : generated.getPhases()) {
            RoadmapPhase phase = RoadmapPhase.builder()
                    .id(UUID.randomUUID().toString())
                    .roadmap(roadmap)
                    .phaseOrder(pr.getPhaseOrder())
                    .title(pr.getTitle())
                    .objective(pr.getObjective())
                    .startWeek(pr.getStartWeek())
                    .endWeek(pr.getEndWeek())
                    .status(RoadmapItemStatus.NOT_STARTED)
                    .build();

            List<RoadmapMilestone> milestoneEntities = new ArrayList<>();

            for (RoadmapMilestoneResponse mr : pr.getMilestones()) {
                Skill skill = null;
                if (mr.getSkillId() != null) {
                    skill = skillCache.computeIfAbsent(mr.getSkillId(),
                            id -> skillRepository.findById(id).orElse(null));
                }

                RoadmapMilestone milestone = RoadmapMilestone.builder()
                        .id(UUID.randomUUID().toString())
                        .phase(phase)
                        .skill(skill)
                        .title(mr.getTitle())
                        .description(mr.getDescription())
                        .targetLevel(mr.getTargetLevel())
                        .priority(mr.getPriority())
                        .estimatedHours(mr.getEstimatedHours())
                        .startWeek(mr.getStartWeek())
                        .endWeek(mr.getEndWeek())
                        .status(RoadmapItemStatus.NOT_STARTED)
                        .build();

                List<RoadmapTask> taskEntities = new ArrayList<>();
                for (RoadmapTaskResponse tr : mr.getTasks()) {
                    RoadmapTaskType type = RoadmapTaskType.valueOf(tr.getTaskType().toUpperCase());
                    Skill reqSkill = null;
                    if (tr.getSourceRequirementSkillId() != null) {
                        reqSkill = skillCache.computeIfAbsent(tr.getSourceRequirementSkillId(),
                                id -> skillRepository.findById(id).orElse(null));
                    }
                    RoadmapTask task = RoadmapTask.builder()
                            .id(UUID.randomUUID().toString())
                            .milestone(milestone)
                            .taskOrder(tr.getTaskOrder())
                            .taskType(type)
                            .title(tr.getTitle())
                            .description(tr.getDescription())
                            .estimatedHours(tr.getEstimatedHours())
                            .plannedWeek(tr.getPlannedWeek())
                            .status(RoadmapItemStatus.NOT_STARTED)
                            .sourceRequirementSkill(reqSkill)
                            .learningOutcome(tr.getLearningOutcome())
                            .effortProvenance(tr.getEffortProvenance())
                            .build();
                    taskEntities.add(task);
                }
                milestone.setTasks(taskEntities);
                milestoneEntities.add(milestone);
            }
            phase.setMilestones(milestoneEntities);
            phaseEntities.add(phase);
        }
        roadmap.setPhases(phaseEntities);

        Roadmap savedRoadmap = roadmapRepository.save(roadmap);

        recordActivity(savedRoadmap, null, RoadmapActivityType.ROADMAP_CREATED,
                String.format("{\"version\":%d,\"durationMonths\":%d,\"weeklyHours\":%d,\"plannedHours\":%.1f,\"bufferRatio\":%.2f,\"sourceEvaluationId\":\"%s\"}",
                        nextVersion, duration, hours, generated.getPlannedHours(), bufferRatio.doubleValue(),
                        escapeJson(gapAnalysis.evaluationId())));

        if (analyticsService != null) {
            try {
                analyticsService.recordEvent(
                        com.skillpilot.service.analytics.ProductEventTaxonomy.ROADMAP_GENERATED,
                        userId,
                        "BACKEND",
                        "ROADMAP",
                        "ROADMAP",
                        savedRoadmap.getId(),
                        java.util.Map.of("careerId", career.getId(), "durationMonths", duration, "weeklyHours", hours, "versionNumber", nextVersion),
                        null,
                        null
                );
            } catch (Exception ignored) {}
        }

        return buildAuthoritativeResponse(savedRoadmap, gapAnalysis);
    }

    public BigDecimal getConfiguredCapacityBufferRatio() {
        return roadmapProperties.resolveValidatedBufferRatio(null);
    }

    @Transactional(readOnly = true)
    public CareerRoadmapResponse getRoadmapForUser(String userId) {
        userTargetCareerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("TargetCareer", "userId", userId));

        Optional<Roadmap> activeOpt = roadmapRepository.findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, RoadmapStatus.ACTIVE);
        if (activeOpt.isEmpty()) {
            throw new ResourceNotFoundException("Roadmap", "userId", userId);
        }

        Roadmap roadmap = activeOpt.get();
        TargetGapAnalysisDto gapAnalysis = fetchTargetGapQuietly(userId);
        return buildAuthoritativeResponse(roadmap, gapAnalysis);
    }

    @Transactional(readOnly = true)
    public List<CareerRoadmapResponse> getRoadmapHistory(String userId) {
        List<Roadmap> all = roadmapRepository.findByUserIdOrderByCreatedAtDesc(userId);
        return all.stream().map(r -> {
            int totalTasks = 0;
            int completedTasks = 0;
            double completedHours = 0.0;
            double plannedHours = 0.0;
            for (RoadmapPhase p : r.getPhases()) {
                for (RoadmapMilestone m : p.getMilestones()) {
                    for (RoadmapTask t : m.getTasks()) {
                        if (t.getStatus() == RoadmapItemStatus.OBSOLETE) continue;
                        totalTasks++;
                        plannedHours = RoadmapGenerationEngine.round1(plannedHours + t.getEstimatedHours());
                        if (t.getStatus() == RoadmapItemStatus.COMPLETED) {
                            completedTasks++;
                            completedHours = RoadmapGenerationEngine.round1(completedHours + t.getEstimatedHours());
                        }
                    }
                }
            }
            int pct = plannedHours > 0.0 ? (int) Math.round((completedHours / plannedHours) * 100) : 0;
            return CareerRoadmapResponse.builder()
                    .id(r.getId())
                    .userId(r.getUser().getId())
                    .careerId(r.getCareer().getId())
                    .careerTitle(r.getCareer().getTitle())
                    .careerCategory(r.getCareer().getCategory())
                    .durationMonths(r.getDurationMonths())
                    .durationWeeks(r.getDurationWeeks())
                    .weeklyHours(r.getWeeklyHours())
                    .capacityBufferRatio(effectiveBufferRatio(r))
                    .plannedHours(plannedHours)
                    .completedHours(completedHours)
                    .remainingHours(RoadmapGenerationEngine.round1(Math.max(0.0, plannedHours - completedHours)))
                    .startDate(r.getStartDate())
                    .expectedEndDate(r.getExpectedEndDate())
                    .status(r.getStatus().name())
                    .algorithmVersion(r.getAlgorithmVersion())
                    .sourceEvaluationId(r.getSourceEvaluation() != null ? r.getSourceEvaluation().getId() : null)
                    .sourceSnapshotSha256(r.getSourceSnapshotSha256())
                    .sourceConfigVersion(r.getSourceConfigVersion())
                    .versionNumber(r.getVersionNumber() != null ? r.getVersionNumber() : 1)
                    .supersedesRoadmapId(r.getSupersedesRoadmap() != null ? r.getSupersedesRoadmap().getId() : null)
                    .progressPercentage(pct)
                    .totalTasksCount(totalTasks)
                    .completedTasksCount(completedTasks)
                    .build();
        }).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public CareerRoadmapResponse getRoadmapById(String userId, String roadmapId) {
        Roadmap roadmap = roadmapRepository.findById(roadmapId)
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap", "id", roadmapId));

        if (!roadmap.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You are not authorized to view this roadmap.");
        }

        TargetGapAnalysisDto gapAnalysis = fetchTargetGapQuietly(userId);
        return buildAuthoritativeResponse(roadmap, gapAnalysis);
    }

    @Transactional
    public CareerRoadmapResponse completeTask(String userId, String taskId, TaskCompletionRequest request) {
        RoadmapTask task = roadmapTaskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("RoadmapTask", "id", taskId));

        Roadmap roadmap = task.getMilestone().getPhase().getRoadmap();
        if (!roadmap.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You are not authorized to modify this task.");
        }

        boolean markCompleted = request.getCompleted() == null || Boolean.TRUE.equals(request.getCompleted());

        if (markCompleted) {
            task.setStatus(RoadmapItemStatus.COMPLETED);
            task.setCompletedAt(LocalDateTime.now());
            if (request.getNote() != null && !request.getNote().isBlank()) {
                task.setNote(request.getNote().trim());
            }
            recordActivity(roadmap, task.getId(), RoadmapActivityType.TASK_COMPLETED,
                    String.format("{\"taskTitle\":\"%s\",\"hours\":%.1f}", escapeJson(task.getTitle()), task.getEstimatedHours()));
            roadmapTaskRepository.save(task);

            if (analyticsService != null) {
                try {
                    analyticsService.recordEvent(
                            com.skillpilot.service.analytics.ProductEventTaxonomy.ROADMAP_TASK_COMPLETED,
                            userId,
                            "BACKEND",
                            "ROADMAP",
                            "ROADMAP_TASK",
                            task.getId(),
                            java.util.Map.of("taskTitle", task.getTitle(), "hours", task.getEstimatedHours()),
                            null,
                            null
                    );
                } catch (Exception ignored) {}
            }

            // Recalculate progress statuses
            recalculateProgressStatuses(roadmap);

            // Early completion adaptation: if all tasks in current week are finished, pull forward eligible task within capacity
            long weeksElapsed = ChronoUnit.WEEKS.between(roadmap.getStartDate(), LocalDate.now()) + 1;
            int currentCalendarWeek = (int) Math.max(1, Math.min(roadmap.getDurationWeeks(), weeksElapsed));

            if (task.getPlannedWeek() <= currentCalendarWeek) {
                boolean weekAllDone = roadmap.getPhases().stream()
                        .flatMap(p -> p.getMilestones().stream())
                        .flatMap(m -> m.getTasks().stream())
                        .filter(t -> t.getPlannedWeek() == currentCalendarWeek && t.getStatus() != RoadmapItemStatus.OBSOLETE)
                        .allMatch(t -> t.getStatus() == RoadmapItemStatus.COMPLETED || t.getStatus() == RoadmapItemStatus.SKIPPED);

                if (weekAllDone) {
                    double currentWeekHours = roadmap.getPhases().stream()
                            .flatMap(p -> p.getMilestones().stream())
                            .flatMap(m -> m.getTasks().stream())
                            .filter(t -> t.getPlannedWeek() == currentCalendarWeek && t.getStatus() != RoadmapItemStatus.OBSOLETE)
                            .mapToDouble(RoadmapTask::getEstimatedHours)
                            .sum();
                    double weeklyCapacity = RoadmapGenerationEngine.round1(roadmap.getWeeklyHours() * effectiveBufferRatio(roadmap));

                    RoadmapTask candidate = null;
                    int candidatePrevWeek = -1;
                    for (int w = currentCalendarWeek + 1; w <= roadmap.getDurationWeeks(); w++) {
                        final int targetW = w;
                        List<RoadmapTask> futureTasks = roadmap.getPhases().stream()
                                .flatMap(p -> p.getMilestones().stream())
                                .flatMap(m -> m.getTasks().stream())
                                .filter(t -> t.getPlannedWeek() == targetW && (t.getStatus() == RoadmapItemStatus.NOT_STARTED || t.getStatus() == RoadmapItemStatus.DEFERRED))
                                .sorted(Comparator.comparingInt(RoadmapTask::getTaskOrder))
                                .toList();

                        for (RoadmapTask ft : futureTasks) {
                            if (RoadmapGenerationEngine.round1(currentWeekHours + ft.getEstimatedHours()) <= weeklyCapacity + 0.05) {
                                boolean prereqsSatisfied = true;
                                if (prerequisiteRepository != null && ft.getMilestone().getSkill() != null) {
                                    List<SkillPrerequisite> prereqs = prerequisiteRepository.findBySkillIdAndIsActiveTrue(ft.getMilestone().getSkill().getId());
                                    if (prereqs != null && !prereqs.isEmpty()) {
                                        Set<String> prereqSkillIds = prereqs.stream().map(p -> p.getPrerequisiteSkill().getId()).collect(Collectors.toSet());
                                        for (RoadmapPhase p : roadmap.getPhases()) {
                                            for (RoadmapMilestone m : p.getMilestones()) {
                                                if (m.getSkill() != null && prereqSkillIds.contains(m.getSkill().getId())) {
                                                    boolean allMilestoneDone = m.getTasks().stream()
                                                            .filter(pt -> pt.getStatus() != RoadmapItemStatus.OBSOLETE)
                                                            .allMatch(pt -> pt.getStatus() == RoadmapItemStatus.COMPLETED);
                                                    if (!allMilestoneDone) {
                                                        prereqsSatisfied = false;
                                                        break;
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (prereqsSatisfied) {
                                    candidate = ft;
                                    candidatePrevWeek = targetW;
                                    break;
                                }
                            }
                        }
                        if (candidate != null) break;
                    }

                    if (candidate != null) {
                        candidate.setPlannedWeek(currentCalendarWeek);
                        roadmapTaskRepository.save(candidate);
                        recordActivity(roadmap, candidate.getId(), RoadmapActivityType.TASK_MOVED,
                                String.format("{\"reason\":\"EARLY_COMPLETION_PULL_FORWARD\",\"taskTitle\":\"%s\",\"previousWeek\":%d,\"newWeek\":%d}",
                                        escapeJson(candidate.getTitle()), candidatePrevWeek, currentCalendarWeek));
                    }
                }
            }
        } else {
            task.setStatus(RoadmapItemStatus.NOT_STARTED);
            task.setCompletedAt(null);
            recordActivity(roadmap, task.getId(), RoadmapActivityType.TASK_REOPENED,
                    String.format("{\"taskTitle\":\"%s\"}", escapeJson(task.getTitle())));
            roadmapTaskRepository.save(task);
            recalculateProgressStatuses(roadmap);
        }

        TargetGapAnalysisDto gapAnalysis = fetchTargetGapQuietly(userId);
        return buildAuthoritativeResponse(roadmap, gapAnalysis);
    }

    @Transactional
    public CareerRoadmapResponse moveTask(String userId, String taskId, TaskMoveRequest request) {
        RoadmapTask task = roadmapTaskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("RoadmapTask", "id", taskId));

        Roadmap roadmap = task.getMilestone().getPhase().getRoadmap();
        if (!roadmap.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You are not authorized to modify this task.");
        }

        if (task.getStatus() == RoadmapItemStatus.COMPLETED) {
            throw new BadRequestException("Completed tasks cannot be moved.");
        }
        if (task.getStatus() == RoadmapItemStatus.OBSOLETE) {
            throw new BadRequestException("Obsolete tasks cannot be moved.");
        }

        int targetWeek = request.getNewPlannedWeek();
        if (targetWeek < 1 || targetWeek > roadmap.getDurationWeeks()) {
            throw new BadRequestException(String.format("Planned week must be between 1 and %d.", roadmap.getDurationWeeks()));
        }

        // Validate weekly capacity constraint
        double existingHoursInTargetWeek = roadmap.getPhases().stream()
                .flatMap(p -> p.getMilestones().stream())
                .flatMap(m -> m.getTasks().stream())
                .filter(t -> !t.getId().equals(taskId) && t.getPlannedWeek() == targetWeek && t.getStatus() != RoadmapItemStatus.OBSOLETE)
                .mapToDouble(RoadmapTask::getEstimatedHours)
                .sum();

        double weeklyCapacity = RoadmapGenerationEngine.round1(roadmap.getWeeklyHours() * effectiveBufferRatio(roadmap));
        double projectedHours = RoadmapGenerationEngine.round1(existingHoursInTargetWeek + task.getEstimatedHours());

        if (projectedHours > weeklyCapacity + 0.05) {
            throw new BadRequestException("This task would exceed this week's planned capacity.");
        }

        // Validate prerequisite ordering
        if (prerequisiteRepository != null && task.getMilestone().getSkill() != null) {
            String currentSkillId = task.getMilestone().getSkill().getId();

            // 1. Cannot move this task before its prerequisites are completed or scheduled
            List<SkillPrerequisite> prereqs = prerequisiteRepository.findBySkillIdAndIsActiveTrue(currentSkillId);
            if (prereqs != null && !prereqs.isEmpty()) {
                Set<String> prereqSkillIds = prereqs.stream().map(p -> p.getPrerequisiteSkill().getId()).collect(Collectors.toSet());
                for (RoadmapPhase p : roadmap.getPhases()) {
                    for (RoadmapMilestone m : p.getMilestones()) {
                        if (m.getSkill() != null && prereqSkillIds.contains(m.getSkill().getId())) {
                            for (RoadmapTask pt : m.getTasks()) {
                                if (pt.getStatus() != RoadmapItemStatus.COMPLETED && pt.getStatus() != RoadmapItemStatus.OBSOLETE && pt.getPlannedWeek() > targetWeek) {
                                    throw new BadRequestException("Cannot move task before prerequisite skill '" + m.getSkill().getName() + "' is scheduled or completed.");
                                }
                            }
                        }
                    }
                }
            }

            // 2. Cannot move this task after dependent skills that are scheduled earlier
            List<SkillPrerequisite> dependents = prerequisiteRepository.findByPrerequisiteSkillIdAndIsActiveTrue(currentSkillId);
            if (dependents != null && !dependents.isEmpty()) {
                Set<String> depSkillIds = dependents.stream().map(p -> p.getSkill().getId()).collect(Collectors.toSet());
                for (RoadmapPhase p : roadmap.getPhases()) {
                    for (RoadmapMilestone m : p.getMilestones()) {
                        if (m.getSkill() != null && depSkillIds.contains(m.getSkill().getId())) {
                            for (RoadmapTask dt : m.getTasks()) {
                                if (dt.getStatus() != RoadmapItemStatus.OBSOLETE && dt.getPlannedWeek() < targetWeek) {
                                    throw new BadRequestException("Cannot move task after dependent skill '" + m.getSkill().getName() + "' tasks are scheduled.");
                                }
                            }
                        }
                    }
                }
            }
        }

        int previousWeek = task.getPlannedWeek();
        task.setPlannedWeek(targetWeek);
        roadmapTaskRepository.save(task);

        recordActivity(roadmap, task.getId(), RoadmapActivityType.TASK_MOVED,
                String.format("{\"previousWeek\":%d,\"newWeek\":%d}", previousWeek, targetWeek));

        if (analyticsService != null) {
            try {
                analyticsService.recordEvent(
                        com.skillpilot.service.analytics.ProductEventTaxonomy.ROADMAP_TASK_MOVED,
                        userId,
                        "BACKEND",
                        "ROADMAP",
                        "ROADMAP_TASK",
                        task.getId(),
                        java.util.Map.of("previousWeek", previousWeek, "newWeek", targetWeek),
                        null,
                        null
                );
            } catch (Exception ignored) {}
        }

        TargetGapAnalysisDto gapAnalysis = fetchTargetGapQuietly(userId);
        return buildAuthoritativeResponse(roadmap, gapAnalysis);
    }

    @Transactional
    public CareerRoadmapResponse skipTask(String userId, String taskId, TaskSkipRequest request) {
        RoadmapTask task = roadmapTaskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("RoadmapTask", "id", taskId));

        Roadmap roadmap = task.getMilestone().getPhase().getRoadmap();
        if (!roadmap.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You are not authorized to modify this task.");
        }

        if (task.getStatus() == RoadmapItemStatus.COMPLETED) {
            throw new BadRequestException("Completed tasks cannot be skipped.");
        }

        task.setStatus(RoadmapItemStatus.SKIPPED);
        task.setSkippedAt(LocalDateTime.now());
        if (request != null && request.getReason() != null && !request.getReason().isBlank()) {
            task.setNote(request.getReason().trim());
        }
        roadmapTaskRepository.save(task);

        String reason = (request != null && request.getReason() != null) ? request.getReason().trim() : "Skipped by user";
        recordActivity(roadmap, task.getId(), RoadmapActivityType.TASK_SKIPPED,
                String.format("{\"taskTitle\":\"%s\",\"reason\":\"%s\"}", escapeJson(task.getTitle()), escapeJson(reason)));

        if (analyticsService != null) {
            try {
                analyticsService.recordEvent(
                        com.skillpilot.service.analytics.ProductEventTaxonomy.ROADMAP_TASK_SKIPPED,
                        userId,
                        "BACKEND",
                        "ROADMAP",
                        "ROADMAP_TASK",
                        task.getId(),
                        java.util.Map.of("taskTitle", task.getTitle()),
                        null,
                        null
                );
            } catch (Exception ignored) {}
        }

        recalculateProgressStatuses(roadmap);

        TargetGapAnalysisDto gapAnalysis = fetchTargetGapQuietly(userId);
        return buildAuthoritativeResponse(roadmap, gapAnalysis);
    }

    @Transactional
    public CareerRoadmapResponse deferTask(String userId, String taskId, TaskDeferRequest request) {
        RoadmapTask task = roadmapTaskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("RoadmapTask", "id", taskId));

        Roadmap roadmap = task.getMilestone().getPhase().getRoadmap();
        if (!roadmap.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You are not authorized to modify this task.");
        }

        if (task.getStatus() == RoadmapItemStatus.COMPLETED) {
            throw new BadRequestException("Completed tasks cannot be deferred.");
        }
        if (task.getStatus() == RoadmapItemStatus.SKIPPED) {
            throw new BadRequestException("Skipped tasks cannot be deferred.");
        }

        int deferWeeks = (request != null && request.getDeferWeeks() != null) ? request.getDeferWeeks() : 1;
        if (deferWeeks < 1) deferWeeks = 1;

        int candidateWeek = task.getPlannedWeek() + deferWeeks;
        if (candidateWeek > roadmap.getDurationWeeks()) {
            throw new BadRequestException(String.format("Cannot defer task beyond roadmap duration of %d weeks.", roadmap.getDurationWeeks()));
        }

        double weeklyCapacity = RoadmapGenerationEngine.round1(roadmap.getWeeklyHours() * effectiveBufferRatio(roadmap));

        // Find next week from candidateWeek up to durationWeeks that has capacity
        int targetWeek = -1;
        for (int w = candidateWeek; w <= roadmap.getDurationWeeks(); w++) {
            final int target = w;
            double hoursInW = roadmap.getPhases().stream()
                    .flatMap(p -> p.getMilestones().stream())
                    .flatMap(m -> m.getTasks().stream())
                    .filter(t -> !t.getId().equals(taskId) && t.getPlannedWeek() == target && t.getStatus() != RoadmapItemStatus.OBSOLETE)
                    .mapToDouble(RoadmapTask::getEstimatedHours)
                    .sum();
            if (RoadmapGenerationEngine.round1(hoursInW + task.getEstimatedHours()) <= weeklyCapacity + 0.05) {
                targetWeek = w;
                break;
            }
        }

        if (targetWeek == -1) {
            throw new BadRequestException("Cannot defer task: remaining weeks would exceed capacity limits.");
        }

        int previousWeek = task.getPlannedWeek();
        task.setPlannedWeek(targetWeek);
        task.setStatus(RoadmapItemStatus.DEFERRED);
        roadmapTaskRepository.save(task);

        String reason = (request != null && request.getReason() != null) ? request.getReason().trim() : "Deferred by user";
        recordActivity(roadmap, task.getId(), RoadmapActivityType.TASK_DEFERRED,
                String.format("{\"taskTitle\":\"%s\",\"previousWeek\":%d,\"newWeek\":%d,\"reason\":\"%s\"}",
                        escapeJson(task.getTitle()), previousWeek, targetWeek, escapeJson(reason)));

        if (analyticsService != null) {
            try {
                analyticsService.recordEvent(
                        com.skillpilot.service.analytics.ProductEventTaxonomy.ROADMAP_TASK_DEFERRED,
                        userId,
                        "BACKEND",
                        "ROADMAP",
                        "ROADMAP_TASK",
                        task.getId(),
                        java.util.Map.of("previousWeek", previousWeek, "newWeek", targetWeek),
                        null,
                        null
                );
            } catch (Exception ignored) {}
        }

        recalculateProgressStatuses(roadmap);

        TargetGapAnalysisDto gapAnalysis = fetchTargetGapQuietly(userId);
        return buildAuthoritativeResponse(roadmap, gapAnalysis);
    }

    @Transactional
    public CareerRoadmapResponse replanRoadmap(String userId) {
        Optional<Roadmap> activeOpt = roadmapRepository.findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, RoadmapStatus.ACTIVE);
        if (activeOpt.isEmpty()) {
            throw new ResourceNotFoundException("Roadmap", "userId", userId);
        }
        Roadmap roadmap = activeOpt.get();

        UserTargetCareer currentTarget = userTargetCareerRepository.findByUserId(userId)
                .orElseThrow(() -> new BadRequestException("No career target selected."));
        if (!currentTarget.getCareer().getId().equals(roadmap.getCareer().getId())) {
            throw new BadRequestException("Target career has changed. Please regenerate your roadmap for the new target career.");
        }

        TargetGapAnalysisDto currentGaps = requirePhase4Evaluation(userId);

        // 1. Identify closed gaps (strictly from Phase 4 metSkills)
        Set<String> closedSkillIds = new HashSet<>();
        if (currentGaps.metSkills() != null) {
            for (var met : currentGaps.metSkills()) {
                if (met != null && met.skillId() != null) {
                    closedSkillIds.add(met.skillId());
                }
            }
        }

        // Preserve completed tasks, notes, and existing task IDs; obsolete uncompleted tasks for closed gaps
        int obsoletedTasksCount = 0;
        Set<String> existingActiveSkillIds = new HashSet<>();
        double[] weekLoad = new double[roadmap.getDurationWeeks() + 1];
        double accumulatedHours = 0.0;

        for (RoadmapPhase phase : roadmap.getPhases()) {
            for (RoadmapMilestone milestone : phase.getMilestones()) {
                String msSkillId = milestone.getSkill() != null ? milestone.getSkill().getId() : null;
                boolean isClosed = msSkillId != null && closedSkillIds.contains(msSkillId);

                boolean hasActiveUncompleted = false;
                for (RoadmapTask task : milestone.getTasks()) {
                    if (isClosed && task.getStatus() != RoadmapItemStatus.COMPLETED && task.getStatus() != RoadmapItemStatus.OBSOLETE) {
                        task.setStatus(RoadmapItemStatus.OBSOLETE);
                        task.setNote(appendNote(task.getNote(), "Gap closed by updated Phase 4 evaluation."));
                        roadmapTaskRepository.save(task);
                        obsoletedTasksCount++;
                    } else if (task.getStatus() != RoadmapItemStatus.OBSOLETE) {
                        if (task.getStatus() != RoadmapItemStatus.COMPLETED) {
                            hasActiveUncompleted = true;
                        }
                        int w = Math.max(1, Math.min(roadmap.getDurationWeeks(), task.getPlannedWeek()));
                        weekLoad[w] = RoadmapGenerationEngine.round1(weekLoad[w] + task.getEstimatedHours());
                        accumulatedHours = RoadmapGenerationEngine.round1(accumulatedHours + task.getEstimatedHours());
                    }
                }
                if (msSkillId != null && hasActiveUncompleted) {
                    existingActiveSkillIds.add(msSkillId);
                }
            }
        }

        if (obsoletedTasksCount > 0) {
            recordActivity(roadmap, null, RoadmapActivityType.SKILL_EVIDENCE_CHANGED,
                    String.format("{\"action\":\"OBSOLETED_CLOSED_GAPS\",\"obsoletedTasks\":%d}", obsoletedTasksCount));
        }

        // 2. Schedule newly unmet Phase 4 gaps that do not already have active tasks (no duplicate tasks)
        double bufferRatio = effectiveBufferRatio(roadmap);
        double weeklyCapacity = RoadmapGenerationEngine.round1(roadmap.getWeeklyHours() * bufferRatio);
        double planningBudget = RoadmapGenerationEngine.round1(roadmap.getDurationWeeks() * roadmap.getWeeklyHours() * bufferRatio);
        double maxTaskHours = weeklyCapacity <= 3.5 ? Math.min(weeklyCapacity, 2.0) : Math.min(weeklyCapacity, 3.5);

        List<RoadmapGenerationEngine.PlannedGap> newlyUnmet = roadmapGenerationEngine.buildOrderedPhase4Gaps(
                currentGaps, existingActiveSkillIds);

        int addedSkillsCount = 0;
        int deferredSkillsCount = 0;
        List<RoadmapDeferredGapResponse> replanDeferredGaps = new ArrayList<>();
        RoadmapPhase targetPhase = roadmap.getPhases().isEmpty() ? null : roadmap.getPhases().get(roadmap.getPhases().size() - 1);

        if (targetPhase != null && !newlyUnmet.isEmpty()) {
            long weeksElapsed = ChronoUnit.WEEKS.between(roadmap.getStartDate(), LocalDate.now()) + 1;
            int startSearchWeek = (int) Math.max(1, Math.min(roadmap.getDurationWeeks(), weeksElapsed));

            for (RoadmapGenerationEngine.PlannedGap gap : newlyUnmet) {
                List<RoadmapTaskResponse> candidateTasks = roadmapGenerationEngine.buildTasksForPlannedGap(gap, maxTaskHours);
                double gapTotal = RoadmapGenerationEngine.round1(candidateTasks.stream()
                        .mapToDouble(RoadmapTaskResponse::getEstimatedHours).sum());

                if (RoadmapGenerationEngine.round1(accumulatedHours + gapTotal) > planningBudget) {
                    deferredSkillsCount++;
                    replanDeferredGaps.add(RoadmapDeferredGapResponse.builder()
                            .skillId(gap.getSkillId())
                            .skillName(gap.getSkillName())
                            .currentLevel(gap.getCurrentLevel())
                            .requiredLevel(gap.getRequiredLevel())
                            .priority(gap.getPriority())
                            .estimatedHours(gapTotal)
                            .reason(String.format("Exceeds %d-month planning budget (%.1f hrs at %.0f%% capacity)",
                                    roadmap.getDurationMonths(), planningBudget, bufferRatio * 100.0))
                            .build());
                    continue;
                }

                double[] trialWeekLoad = Arrays.copyOf(weekLoad, weekLoad.length);
                boolean canFit = true;
                int searchWeek = startSearchWeek;
                for (RoadmapTaskResponse tr : candidateTasks) {
                    int placed = -1;
                    for (int w = searchWeek; w <= roadmap.getDurationWeeks(); w++) {
                        if (RoadmapGenerationEngine.round1(trialWeekLoad[w] + tr.getEstimatedHours()) <= weeklyCapacity) {
                            placed = w;
                            break;
                        }
                    }
                    if (placed == -1) {
                        canFit = false;
                        break;
                    }
                    trialWeekLoad[placed] = RoadmapGenerationEngine.round1(trialWeekLoad[placed] + tr.getEstimatedHours());
                    tr.setPlannedWeek(placed);
                    searchWeek = placed;
                }

                if (!canFit) {
                    deferredSkillsCount++;
                    replanDeferredGaps.add(RoadmapDeferredGapResponse.builder()
                            .skillId(gap.getSkillId())
                            .skillName(gap.getSkillName())
                            .currentLevel(gap.getCurrentLevel())
                            .requiredLevel(gap.getRequiredLevel())
                            .priority(gap.getPriority())
                            .estimatedHours(gapTotal)
                            .reason(String.format("Cannot fit within remaining weeks without exceeding weekly planned capacity (%.1f hrs/wk)",
                                    weeklyCapacity))
                            .build());
                    continue;
                }

                weekLoad = trialWeekLoad;
                accumulatedHours = RoadmapGenerationEngine.round1(accumulatedHours + gapTotal);

                Skill skill = skillRepository.findById(gap.getSkillId()).orElse(null);
                int mStart = candidateTasks.stream().mapToInt(RoadmapTaskResponse::getPlannedWeek).min().orElse(startSearchWeek);
                int mEnd = candidateTasks.stream().mapToInt(RoadmapTaskResponse::getPlannedWeek).max().orElse(startSearchWeek);

                RoadmapMilestone newMilestone = RoadmapMilestone.builder()
                        .id(UUID.randomUUID().toString())
                        .phase(targetPhase)
                        .skill(skill)
                        .title(String.format("Master %s Capability (Target Level %d)", gap.getSkillName(), gap.getRequiredLevel()))
                        .description(String.format("Added by adaptive replan for %s.", roadmap.getCareer().getTitle()))
                        .targetLevel(gap.getRequiredLevel())
                        .priority(gap.getPriority())
                        .estimatedHours(gapTotal)
                        .startWeek(mStart)
                        .endWeek(mEnd)
                        .status(RoadmapItemStatus.NOT_STARTED)
                        .tasks(new ArrayList<>())
                        .build();

                for (RoadmapTaskResponse tr : candidateTasks) {
                    RoadmapTask taskEntity = RoadmapTask.builder()
                            .id(UUID.randomUUID().toString())
                            .milestone(newMilestone)
                            .taskOrder(tr.getTaskOrder())
                            .taskType(RoadmapTaskType.valueOf(tr.getTaskType().toUpperCase()))
                            .title(tr.getTitle())
                            .description(tr.getDescription())
                            .estimatedHours(tr.getEstimatedHours())
                            .plannedWeek(tr.getPlannedWeek())
                            .status(RoadmapItemStatus.NOT_STARTED)
                            .sourceRequirementSkill(skill)
                            .learningOutcome(tr.getLearningOutcome())
                            .effortProvenance(tr.getEffortProvenance())
                            .build();
                    newMilestone.getTasks().add(taskEntity);
                }
                roadmapMilestoneRepository.save(newMilestone);
                targetPhase.getMilestones().add(newMilestone);
                addedSkillsCount++;
            }
        }

        // 3. Update Phase 4 lineage and persisted deferred gaps explicitly on adaptive replan
        roadmap.setSourceEvaluation(resolveEvaluationEntity(currentGaps.evaluationId()));
        roadmap.setSourceSnapshotSha256(currentGaps.inputSnapshotSha256());
        roadmap.setSourceConfigVersion(currentGaps.configVersion());
        roadmap.setSourceGapSnapshot(buildPhase4GapSnapshot(roadmap.getCareer().getId(), currentGaps, replanDeferredGaps));
        roadmap.setAdaptiveStatus("ADAPTED");
        roadmapRepository.save(roadmap);

        recordActivity(roadmap, null, RoadmapActivityType.TASK_REPLANNED,
                String.format("{\"reason\":\"ADAPTIVE_REPLAN_EXECUTED\",\"obsoletedTasks\":%d,\"addedSkills\":%d,\"deferredSkills\":%d,\"sourceEvaluationId\":\"%s\"}",
                        obsoletedTasksCount, addedSkillsCount, deferredSkillsCount, escapeJson(currentGaps.evaluationId())));

        recalculateProgressStatuses(roadmap);
        return buildAuthoritativeResponse(roadmap, currentGaps);
    }

    @Transactional
    public CareerRoadmapResponse addNoteToTask(String userId, String taskId, TaskNoteRequest request) {
        RoadmapTask task = roadmapTaskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("RoadmapTask", "id", taskId));

        Roadmap roadmap = task.getMilestone().getPhase().getRoadmap();
        if (!roadmap.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You are not authorized to modify this task.");
        }

        task.setNote(request.getNote() != null ? request.getNote().trim() : null);
        roadmapTaskRepository.save(task);

        recordActivity(roadmap, task.getId(), RoadmapActivityType.TASK_NOTE_ADDED,
                String.format("{\"taskTitle\":\"%s\"}", escapeJson(task.getTitle())));

        TargetGapAnalysisDto gapAnalysis = fetchTargetGapQuietly(userId);
        return buildAuthoritativeResponse(roadmap, gapAnalysis);
    }

    @Transactional
    public CareerRoadmapResponse updatePreferences(String userId, RoadmapPreferencesRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        if (request.getDurationMonths() != null) {
            if (request.getDurationMonths() != 3 && request.getDurationMonths() != 6 && request.getDurationMonths() != 12) {
                throw new BadRequestException("Duration must be 3, 6, or 12 months.");
            }
            user.setPreferredRoadmapDuration(request.getDurationMonths());
        }

        if (request.getWeeklyHours() != null) {
            if (request.getWeeklyHours() < 2 || request.getWeeklyHours() > 60) {
                throw new BadRequestException("Weekly learning capacity must be between 2 and 60 hours.");
            }
            user.setWeeklyHoursAvailable(request.getWeeklyHours());
        }

        userRepository.save(user);

        return getRoadmapForUser(userId);
    }

    @Transactional
    public CareerRoadmapResponse regenerateRoadmap(String userId, RoadmapGenerateRequest request) {
        Integer duration = request != null ? request.getDurationMonths() : null;
        Integer hours = request != null ? request.getWeeklyHours() : null;
        BigDecimal buffer = request != null ? request.getCapacityBufferRatio() : null;
        String desiredLevel = request != null ? request.getDesiredLevel() : null;
        String personalInstructions = request != null ? request.getPersonalInstructions() : null;
        CareerRoadmapResponse newRoadmap = generateAndPersistRoadmap(
                userId, duration, hours, buffer, desiredLevel, personalInstructions);

        Roadmap activeRoadmap = roadmapRepository.findById(newRoadmap.getId()).orElse(null);
        if (activeRoadmap != null) {
            recordActivity(activeRoadmap, null, RoadmapActivityType.ROADMAP_REGENERATED,
                    String.format("{\"version\":%d,\"supersedesRoadmapId\":\"%s\"}",
                            newRoadmap.getVersionNumber() != null ? newRoadmap.getVersionNumber() : 1,
                            escapeJson(newRoadmap.getSupersedesRoadmapId())));
        }

        if (analyticsService != null) {
            try {
                analyticsService.recordEvent(
                        com.skillpilot.service.analytics.ProductEventTaxonomy.ROADMAP_REGENERATED,
                        userId,
                        "BACKEND",
                        "ROADMAP",
                        "ROADMAP",
                        newRoadmap.getId(),
                        null,
                        null,
                        null
                );
            } catch (Exception ignored) {}
        }

        return newRoadmap;
    }

    @Transactional
    public RoadmapMilestoneResponse updateMilestoneProgress(
            String userId,
            String roadmapId,
            String milestoneId,
            MilestoneProgressUpdateRequest request) {

        RoadmapMilestone milestone = roadmapMilestoneRepository.findById(milestoneId)
                .orElseThrow(() -> new ResourceNotFoundException("RoadmapMilestone", "id", milestoneId));

        Roadmap roadmap = milestone.getPhase().getRoadmap();
        if (!roadmap.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You are not authorized to modify this milestone.");
        }

        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            boolean completeAll = "completed".equalsIgnoreCase(request.getStatus().trim());
            for (RoadmapTask task : milestone.getTasks()) {
                if (task.getStatus() != RoadmapItemStatus.OBSOLETE) {
                    task.setStatus(completeAll ? RoadmapItemStatus.COMPLETED : RoadmapItemStatus.NOT_STARTED);
                    task.setCompletedAt(completeAll ? LocalDateTime.now() : null);
                }
            }
            roadmapTaskRepository.saveAll(milestone.getTasks());
        }

        recalculateProgressStatuses(roadmap);

        return toMilestoneResponse(milestone);
    }

    private void recalculateProgressStatuses(Roadmap roadmap) {
        boolean allMilestonesCompleted = true;

        for (RoadmapPhase phase : roadmap.getPhases()) {
            boolean allInPhaseCompleted = true;
            boolean anyInPhaseStarted = false;

            for (RoadmapMilestone milestone : phase.getMilestones()) {
                List<RoadmapTask> activeTasks = milestone.getTasks().stream()
                        .filter(t -> t.getStatus() != RoadmapItemStatus.OBSOLETE)
                        .toList();

                int totalTasks = activeTasks.size();
                long completedTasks = activeTasks.stream()
                        .filter(t -> t.getStatus() == RoadmapItemStatus.COMPLETED)
                        .count();

                if (completedTasks == totalTasks && totalTasks > 0) {
                    milestone.setStatus(RoadmapItemStatus.COMPLETED);
                } else if (completedTasks > 0) {
                    milestone.setStatus(RoadmapItemStatus.IN_PROGRESS);
                    anyInPhaseStarted = true;
                    allInPhaseCompleted = false;
                } else if (totalTasks == 0) {
                    milestone.setStatus(RoadmapItemStatus.COMPLETED);
                } else {
                    milestone.setStatus(RoadmapItemStatus.NOT_STARTED);
                    allInPhaseCompleted = false;
                }
                roadmapMilestoneRepository.save(milestone);
            }

            if (allInPhaseCompleted && !phase.getMilestones().isEmpty()) {
                phase.setStatus(RoadmapItemStatus.COMPLETED);
            } else if (anyInPhaseStarted) {
                phase.setStatus(RoadmapItemStatus.IN_PROGRESS);
                allMilestonesCompleted = false;
            } else {
                phase.setStatus(RoadmapItemStatus.NOT_STARTED);
                allMilestonesCompleted = false;
            }
            roadmapPhaseRepository.save(phase);
        }

        if (allMilestonesCompleted && !roadmap.getPhases().isEmpty()) {
            roadmap.setStatus(RoadmapStatus.COMPLETED);
        } else if (roadmap.getStatus() == RoadmapStatus.COMPLETED) {
            roadmap.setStatus(RoadmapStatus.ACTIVE);
        }
        roadmapRepository.save(roadmap);
    }

    private void recordActivity(Roadmap roadmap, String taskId, RoadmapActivityType type, String metadata) {
        RoadmapActivity activity = RoadmapActivity.builder()
                .id(UUID.randomUUID().toString())
                .roadmap(roadmap)
                .taskId(taskId)
                .activityType(type)
                .metadata(metadata)
                .build();
        roadmapActivityRepository.save(activity);
    }

    private CareerRoadmapResponse buildAuthoritativeResponse(Roadmap roadmap, TargetGapAnalysisDto gapAnalysis) {
        double totalPlannedHours = 0.0;
        double completedHours = 0.0;
        int totalTasks = 0;
        int completedTasks = 0;
        int totalMilestones = 0;
        int completedMilestones = 0;
        Set<String> provisionalSkills = new HashSet<>();

        // Calculate current calendar week
        long weeksElapsed = ChronoUnit.WEEKS.between(roadmap.getStartDate(), LocalDate.now()) + 1;
        int currentCalendarWeek = (int) Math.max(1, Math.min(roadmap.getDurationWeeks(), weeksElapsed));

        List<RoadmapPhaseResponse> phaseResponses = new ArrayList<>();
        List<RoadmapTask> allOpenTasks = new ArrayList<>();

        for (RoadmapPhase phase : roadmap.getPhases()) {
            double phasePlanned = 0.0;
            double phaseCompleted = 0.0;
            List<RoadmapMilestoneResponse> milestoneResponses = new ArrayList<>();

            for (RoadmapMilestone milestone : phase.getMilestones()) {
                totalMilestones++;
                if (milestone.getStatus() == RoadmapItemStatus.COMPLETED) {
                    completedMilestones++;
                }

                double msPlanned = 0.0;
                double msCompleted = 0.0;
                String msEffortProvenance = null;
                List<RoadmapTaskResponse> taskResponses = new ArrayList<>();

                for (RoadmapTask task : milestone.getTasks()) {
                    if (task.getEffortProvenance() != null && msEffortProvenance == null) {
                        msEffortProvenance = task.getEffortProvenance();
                    }
                    if (RoadmapGenerationEngine.EFFORT_PROVENANCE_PROVISIONAL.equals(task.getEffortProvenance())
                            && task.getStatus() != RoadmapItemStatus.OBSOLETE) {
                        String key = task.getSourceRequirementSkill() != null
                                ? task.getSourceRequirementSkill().getId()
                                : (milestone.getSkill() != null ? milestone.getSkill().getId() : task.getId());
                        provisionalSkills.add(key);
                    }

                    // Obsolete tasks do not count towards planned hours
                    if (task.getStatus() == RoadmapItemStatus.OBSOLETE) {
                        taskResponses.add(RoadmapTaskResponse.builder()
                                .id(task.getId())
                                .milestoneId(milestone.getId())
                                .taskOrder(task.getTaskOrder())
                                .taskType(task.getTaskType().name())
                                .title(task.getTitle())
                                .description(task.getDescription())
                                .estimatedHours(task.getEstimatedHours())
                                .plannedWeek(task.getPlannedWeek())
                                .status("OBSOLETE")
                                .completedAt(task.getCompletedAt())
                                .skippedAt(task.getSkippedAt())
                                .note(task.getNote())
                                .sourceRequirementSkillId(task.getSourceRequirementSkill() != null ? task.getSourceRequirementSkill().getId() : null)
                                .learningOutcome(task.getLearningOutcome())
                                .effortProvenance(task.getEffortProvenance())
                                .build());
                        continue;
                    }

                    totalTasks++;
                    msPlanned = RoadmapGenerationEngine.round1(msPlanned + task.getEstimatedHours());

                    if (task.getStatus() == RoadmapItemStatus.COMPLETED) {
                        completedTasks++;
                        msCompleted = RoadmapGenerationEngine.round1(msCompleted + task.getEstimatedHours());
                    } else if (task.getStatus() != RoadmapItemStatus.SKIPPED) {
                        allOpenTasks.add(task);
                    }

                    String effectiveStatus = task.getStatus().name();
                    if ((task.getStatus() == RoadmapItemStatus.NOT_STARTED || task.getStatus() == RoadmapItemStatus.DEFERRED)
                            && task.getPlannedWeek() < currentCalendarWeek) {
                        effectiveStatus = "OVERDUE";
                    }

                    taskResponses.add(RoadmapTaskResponse.builder()
                            .id(task.getId())
                            .milestoneId(milestone.getId())
                            .taskOrder(task.getTaskOrder())
                            .taskType(task.getTaskType().name())
                            .title(task.getTitle())
                            .description(task.getDescription())
                            .estimatedHours(task.getEstimatedHours())
                            .plannedWeek(task.getPlannedWeek())
                            .status(effectiveStatus)
                            .completedAt(task.getCompletedAt())
                            .skippedAt(task.getSkippedAt())
                            .note(task.getNote())
                            .sourceRequirementSkillId(task.getSourceRequirementSkill() != null ? task.getSourceRequirementSkill().getId() : null)
                            .learningOutcome(task.getLearningOutcome())
                            .effortProvenance(task.getEffortProvenance())
                            .build());
                }

                phasePlanned = RoadmapGenerationEngine.round1(phasePlanned + msPlanned);
                phaseCompleted = RoadmapGenerationEngine.round1(phaseCompleted + msCompleted);

                int msPct = msPlanned > 0.0 ? (int) Math.round((msCompleted / msPlanned) * 100) : 0;

                milestoneResponses.add(RoadmapMilestoneResponse.builder()
                        .id(milestone.getId())
                        .phaseId(phase.getId())
                        .skillId(milestone.getSkill() != null ? milestone.getSkill().getId() : null)
                        .skillName(milestone.getSkill() != null ? milestone.getSkill().getName() : null)
                        .title(milestone.getTitle())
                        .description(milestone.getDescription())
                        .targetLevel(milestone.getTargetLevel())
                        .priority(milestone.getPriority())
                        .estimatedHours(msPlanned)
                        .completedHours(msCompleted)
                        .startWeek(milestone.getStartWeek())
                        .endWeek(milestone.getEndWeek())
                        .status(milestone.getStatus().name())
                        .completionPercentage(msPct)
                        .tasksCount((int) milestone.getTasks().stream().filter(t -> t.getStatus() != RoadmapItemStatus.OBSOLETE).count())
                        .completedTasksCount((int) milestone.getTasks().stream().filter(t -> t.getStatus() == RoadmapItemStatus.COMPLETED).count())
                        .effortProvenance(msEffortProvenance)
                        .effortConfidence(RoadmapGenerationEngine.EFFORT_PROVENANCE_PROVISIONAL.equals(msEffortProvenance)
                                ? RoadmapGenerationEngine.CONFIDENCE_PROVISIONAL
                                : (msEffortProvenance != null ? "MEDIUM" : null))
                        .tasks(taskResponses)
                        .build());
            }

            totalPlannedHours = RoadmapGenerationEngine.round1(totalPlannedHours + phasePlanned);
            completedHours = RoadmapGenerationEngine.round1(completedHours + phaseCompleted);

            int phasePct = phasePlanned > 0.0 ? (int) Math.round((phaseCompleted / phasePlanned) * 100) : 0;

            phaseResponses.add(RoadmapPhaseResponse.builder()
                    .id(phase.getId())
                    .phaseOrder(phase.getPhaseOrder())
                    .title(phase.getTitle())
                    .objective(phase.getObjective())
                    .startWeek(phase.getStartWeek())
                    .endWeek(phase.getEndWeek())
                    .status(phase.getStatus().name())
                    .completionPercentage(phasePct)
                    .estimatedHours(phasePlanned)
                    .completedHours(phaseCompleted)
                    .milestones(milestoneResponses)
                    .build());
        }

        double remainingHours = RoadmapGenerationEngine.round1(Math.max(0.0, totalPlannedHours - completedHours));
        int progressPercentage = totalPlannedHours > 0.0
                ? (int) Math.round((completedHours / totalPlannedHours) * 100)
                : 0;

        // Weekly utilization & planning budget using persisted roadmap capacity_buffer_ratio
        double bufferRatio = effectiveBufferRatio(roadmap);
        double weeklyCapacityHours = RoadmapGenerationEngine.round1(roadmap.getWeeklyHours() * bufferRatio);
        double planningBudgetHours = RoadmapGenerationEngine.round1(roadmap.getDurationWeeks() * roadmap.getWeeklyHours() * bufferRatio);
        double availableHours = (double) (roadmap.getDurationWeeks() * roadmap.getWeeklyHours());

        double weeklyPlannedHours = 0.0;
        for (RoadmapPhase p : roadmap.getPhases()) {
            for (RoadmapMilestone m : p.getMilestones()) {
                for (RoadmapTask t : m.getTasks()) {
                    if (t.getPlannedWeek() == currentCalendarWeek && t.getStatus() != RoadmapItemStatus.OBSOLETE) {
                        weeklyPlannedHours = RoadmapGenerationEngine.round1(weeklyPlannedHours + t.getEstimatedHours());
                    }
                }
            }
        }
        int weeklyUtilization = weeklyCapacityHours > 0.0 ? (int) Math.round((weeklyPlannedHours / weeklyCapacityHours) * 100) : 0;

        // Expected planned hours from persisted capacity buffer
        double expectedPlannedHours = RoadmapGenerationEngine.round1(Math.min(
                currentCalendarWeek * roadmap.getWeeklyHours() * bufferRatio,
                totalPlannedHours
        ));
        double hoursBehind = RoadmapGenerationEngine.round1(Math.max(0.0, expectedPlannedHours - completedHours));

        // Meaningful stale detection (never triggers merely because a new evaluation ID exists with identical snapshot hash)
        User user = roadmap.getUser();
        UserTargetCareer currentTarget = userTargetCareerRepository.findByUserId(user.getId()).orElse(null);
        String[] stale = detectStaleReason(roadmap, user, currentTarget, gapAnalysis);
        boolean isStale = stale != null;
        String staleReasonCode = isStale ? stale[0] : null;
        String staleReason = isStale ? stale[1] : null;

        // On-track calculation
        String onTrackStatus;
        String onTrackMessage;

        if (progressPercentage == 100) {
            onTrackStatus = "COMPLETED";
            onTrackMessage = "Congratulations! You have completed all planned learning milestones in this roadmap.";
        } else if (hoursBehind <= 0.0) {
            onTrackStatus = "ON_TRACK";
            onTrackMessage = String.format("You are on track! Completed %.1f hours through Week %d.", completedHours, currentCalendarWeek);
        } else if (hoursBehind <= (roadmap.getWeeklyHours() * 0.75)) {
            onTrackStatus = "AT_RISK";
            onTrackMessage = String.format("You are about %.1f hours behind planned work. Move a task to next week or adjust this week's load.", hoursBehind);
        } else {
            onTrackStatus = "BEHIND";
            onTrackMessage = String.format("You are %.1f hours behind schedule. Consider moving pending tasks to later weeks.", hoursBehind);
        }

        String adaptiveStatus = isStale ? "STALE" : progressPercentage == 100 ? "COMPLETED" : "ADAPTED".equals(roadmap.getAdaptiveStatus()) ? "ADAPTED" : onTrackStatus;

        // Calculate authoritative Current Focus
        RoadmapCurrentFocusResponse currentFocus = null;
        if (!allOpenTasks.isEmpty() && progressPercentage < 100) {
            // Find best actionable task:
            // 1. IN_PROGRESS task
            // 2. Earliest open task in current week
            // 3. Earliest open task in upcoming weeks
            // 4. Earliest overdue task
            RoadmapTask focusCandidate = allOpenTasks.stream()
                    .filter(t -> t.getStatus() == RoadmapItemStatus.IN_PROGRESS)
                    .findFirst()
                    .orElse(null);

            if (focusCandidate == null) {
                focusCandidate = allOpenTasks.stream()
                        .filter(t -> t.getPlannedWeek() == currentCalendarWeek)
                        .min(Comparator.comparingInt(RoadmapTask::getTaskOrder))
                        .orElse(null);
            }

            if (focusCandidate == null) {
                focusCandidate = allOpenTasks.stream()
                        .filter(t -> t.getPlannedWeek() > currentCalendarWeek)
                        .min(Comparator.comparingInt(RoadmapTask::getPlannedWeek).thenComparingInt(RoadmapTask::getTaskOrder))
                        .orElse(null);
            }

            if (focusCandidate == null) {
                focusCandidate = allOpenTasks.stream()
                        .min(Comparator.comparingInt(RoadmapTask::getPlannedWeek).thenComparingInt(RoadmapTask::getTaskOrder))
                        .orElse(null);
            }

            if (focusCandidate != null) {
                RoadmapMilestone ms = focusCandidate.getMilestone();
                List<String> unblocks = new ArrayList<>();
                String whyMatters = "Target milestone requirement for " + roadmap.getCareer().getTitle() + ".";

                if (prerequisiteRepository != null && ms.getSkill() != null) {
                    List<SkillPrerequisite> dependents = prerequisiteRepository.findByPrerequisiteSkillIdAndIsActiveTrue(ms.getSkill().getId());
                    if (dependents != null && !dependents.isEmpty()) {
                        unblocks = dependents.stream().map(d -> d.getSkill().getName()).distinct().toList();
                        whyMatters = "Critical prerequisite blocking " + String.join(", ", unblocks) + " for " + roadmap.getCareer().getTitle() + ".";
                    }
                }

                currentFocus = RoadmapCurrentFocusResponse.builder()
                        .taskId(focusCandidate.getId())
                        .taskTitle(focusCandidate.getTitle())
                        .taskType(focusCandidate.getTaskType().name())
                        .milestoneId(ms.getId())
                        .milestoneTitle(ms.getTitle())
                        .skillId(ms.getSkill() != null ? ms.getSkill().getId() : null)
                        .skillName(ms.getSkill() != null ? ms.getSkill().getName() : null)
                        .plannedWeek(focusCandidate.getPlannedWeek())
                        .estimatedHours(focusCandidate.getEstimatedHours())
                        .whyThisMatters(whyMatters)
                        .unblocksSkills(unblocks)
                        .status(focusCandidate.getStatus().name())
                        .build();
            }
        }

        // Calculate authoritative Next Best Action
        RoadmapNextActionResponse nextBestAction;
        if (isStale) {
            nextBestAction = RoadmapNextActionResponse.builder()
                    .actionType("REGENERATE_ROADMAP")
                    .title("Replan Your Roadmap")
                    .description(staleReason != null ? staleReason : "Your profile has changed. Replan your roadmap to stay aligned.")
                    .build();
        } else if (progressPercentage == 100) {
            nextBestAction = RoadmapNextActionResponse.builder()
                    .actionType("CELEBRATE_COMPLETION")
                    .title("Roadmap Completed")
                    .description("Congratulations! You have mastered all learning milestones for " + roadmap.getCareer().getTitle() + "!")
                    .build();
        } else if (hoursBehind > (roadmap.getWeeklyHours() * 0.75) || allOpenTasks.stream().anyMatch(t -> t.getPlannedWeek() < currentCalendarWeek)) {
            nextBestAction = RoadmapNextActionResponse.builder()
                    .actionType("RESCHEDULE")
                    .title("Reschedule Overdue Tasks")
                    .description("You have tasks from earlier weeks waiting. Move them forward to keep your schedule realistic.")
                    .build();
        } else if (currentFocus != null && "IN_PROGRESS".equalsIgnoreCase(currentFocus.getStatus())) {
            nextBestAction = RoadmapNextActionResponse.builder()
                    .actionType("CONTINUE_TASK")
                    .title("Continue " + currentFocus.getTaskTitle())
                    .description("Pick up where you left off on " + currentFocus.getTaskTitle() + " (" + currentFocus.getSkillName() + ").")
                    .targetTaskId(currentFocus.getTaskId())
                    .targetSkillId(currentFocus.getSkillId())
                    .build();
        } else if (currentFocus != null) {
            nextBestAction = RoadmapNextActionResponse.builder()
                    .actionType("START_TASK")
                    .title("Start " + currentFocus.getTaskTitle())
                    .description("Begin this week's focus: " + currentFocus.getTaskTitle() + " (" + currentFocus.getSkillName() + ").")
                    .targetTaskId(currentFocus.getTaskId())
                    .targetSkillId(currentFocus.getSkillId())
                    .build();
        } else {
            nextBestAction = RoadmapNextActionResponse.builder()
                    .actionType("REVIEW_TASK")
                    .title("Review Your Learning Plan")
                    .description("Review your upcoming milestones and track your progress.")
                    .build();
        }

        // Recent activity
        List<RoadmapActivityResponse> activityResponses = roadmapActivityRepository
                .findByRoadmapIdOrderByCreatedAtDesc(roadmap.getId())
                .stream()
                .limit(10)
                .map(a -> RoadmapActivityResponse.builder()
                        .id(a.getId())
                        .activityType(a.getActivityType().name())
                        .taskId(a.getTaskId())
                        .metadata(a.getMetadata())
                        .createdAt(a.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        return CareerRoadmapResponse.builder()
                .id(roadmap.getId())
                .userId(roadmap.getUser().getId())
                .careerId(roadmap.getCareer().getId())
                .careerTitle(roadmap.getCareer().getTitle())
                .careerCategory(roadmap.getCareer().getCategory())
                .durationMonths(roadmap.getDurationMonths())
                .durationWeeks(roadmap.getDurationWeeks())
                .weeklyHours(roadmap.getWeeklyHours())
                .availableHours(availableHours)
                .planningBudgetHours(planningBudgetHours)
                .weeklyCapacityHours(weeklyCapacityHours)
                .weeklyPlannedHours(weeklyPlannedHours)
                .weeklyUtilization(weeklyUtilization)
                .capacityBufferRatio(bufferRatio)
                .versionNumber(roadmap.getVersionNumber() != null ? roadmap.getVersionNumber() : 1)
                .supersedesRoadmapId(roadmap.getSupersedesRoadmap() != null ? roadmap.getSupersedesRoadmap().getId() : null)
                .startingLevel(roadmap.getStartingLevel())
                .desiredLevel(roadmap.getDesiredLevel())
                .personalInstructions(roadmap.getPersonalInstructions())
                .preferenceSignals(parsePreferenceSignals(roadmap.getStructuredPreferencesJson()))
                .feasibilityStatus(roadmap.getFeasibilityStatus())
                .estimatedRequiredHours(roadmap.getEstimatedRequiredHours() != null
                        ? roadmap.getEstimatedRequiredHours().doubleValue() : null)
                .planningRationale(roadmap.getPlanningRationale())
                .sourceEvaluationId(roadmap.getSourceEvaluation() != null ? roadmap.getSourceEvaluation().getId() : null)
                .sourceSnapshotSha256(roadmap.getSourceSnapshotSha256())
                .sourceConfigVersion(roadmap.getSourceConfigVersion())
                .plannedHours(totalPlannedHours)
                .completedHours(completedHours)
                .remainingHours(remainingHours)
                .startDate(roadmap.getStartDate())
                .expectedEndDate(roadmap.getExpectedEndDate())
                .status(isStale ? "STALE" : roadmap.getStatus().name())
                .algorithmVersion(roadmap.getAlgorithmVersion())
                .gapFingerprint(roadmap.getGapFingerprint())
                .adaptiveStatus(adaptiveStatus)
                .currentFocus(currentFocus)
                .nextBestAction(nextBestAction)
                .isStale(isStale)
                .staleReason(staleReason)
                .staleReasonCode(staleReasonCode)
                .hasProvisionalMetadata(!provisionalSkills.isEmpty())
                .provisionalSkillCount(provisionalSkills.size())
                .onTrackStatus(onTrackStatus)
                .onTrackMessage(onTrackMessage)
                .currentCalendarWeek(currentCalendarWeek)
                .progressPercentage(progressPercentage)
                .totalMilestonesCount(totalMilestones)
                .completedMilestonesCount(completedMilestones)
                .totalTasksCount(totalTasks)
                .completedTasksCount(completedTasks)
                .deferredGapsCount(resolvePersistedDeferredGaps(roadmap, gapAnalysis).size())
                .deferredGaps(resolvePersistedDeferredGaps(roadmap, gapAnalysis))
                .phases(phaseResponses)
                .recentActivity(activityResponses)
                .overallTimeline(roadmap.getDurationMonths() + " Months Roadmap")
                .overallReadiness(gapAnalysis != null && gapAnalysis.readinessScore() != null
                        ? gapAnalysis.readinessScore().setScale(0, RoundingMode.HALF_UP).intValue()
                        : null)
                .aiExplanation(null)
                .build();
    }

    private double effectiveBufferRatio(Roadmap roadmap) {
        if (roadmap != null && roadmap.getCapacityBufferRatio() != null) {
            return roadmap.getCapacityBufferRatio().doubleValue();
        }
        return RoadmapProperties.DEFAULT_CAPACITY_BUFFER_RATIO.doubleValue();
    }

    private TargetGapAnalysisDto requirePhase4Evaluation(String userId) {
        TargetGapAnalysisDto gap;
        try {
            gap = phase4GuidanceEvaluationService.getTargetGapSnapshot(userId);
        } catch (ResourceNotFoundException ex) {
            throw new BadRequestException("Please select your career target before generating a roadmap.");
        }
        if (gap == null || !gap.hasEvaluation()) {
            throw new BadRequestException("Please run your career guidance evaluation before generating or replanning a roadmap.");
        }
        return gap;
    }

    private TargetGapAnalysisDto fetchTargetGapQuietly(String userId) {
        if (phase4GuidanceEvaluationService == null) {
            return null;
        }
        try {
            return phase4GuidanceEvaluationService.getTargetGapSnapshot(userId);
        } catch (Exception ex) {
            log.debug("No Phase 4 target gap snapshot available for user {}: {}", userId, ex.getMessage());
            return null;
        }
    }

    private Phase4GuidanceEvaluation resolveEvaluationEntity(String evaluationId) {
        if (evaluationId == null || evaluationId.isBlank() || phase4GuidanceEvaluationRepository == null) {
            return null;
        }
        return phase4GuidanceEvaluationRepository.findById(evaluationId).orElse(null);
    }

    /**
     * Meaningful stale detection: returns [staleReasonCode, humanMessage] or null if current.
     * Never marks stale merely because a new evaluation ID exists when inputSnapshotSha256 and configVersion match.
     */
    private String[] detectStaleReason(
            Roadmap roadmap,
            User user,
            UserTargetCareer currentTarget,
            TargetGapAnalysisDto gapAnalysis) {
        if (currentTarget == null || !currentTarget.getCareer().getId().equals(roadmap.getCareer().getId())) {
            return new String[]{"TARGET_CHANGED", "Your target career has changed. Regenerate your roadmap for the new target."};
        }
        if (user.getWeeklyHoursAvailable() != null && !user.getWeeklyHoursAvailable().equals(roadmap.getWeeklyHours())) {
            return new String[]{"PREFERENCES_CHANGED", String.format("Weekly capacity changed from %dh to %dh.", roadmap.getWeeklyHours(), user.getWeeklyHoursAvailable())};
        }
        if (user.getPreferredRoadmapDuration() != null && !user.getPreferredRoadmapDuration().equals(roadmap.getDurationMonths())) {
            return new String[]{"PREFERENCES_CHANGED", String.format("Preferred duration changed from %dm to %dm.", roadmap.getDurationMonths(), user.getPreferredRoadmapDuration())};
        }
        if (gapAnalysis == null || !gapAnalysis.hasEvaluation()) {
            return new String[]{"SOURCE_EVALUATION_UNAVAILABLE", "No current Phase 4 guidance evaluation is available for your target career."};
        }
        if (roadmap.getSourceSnapshotSha256() == null || roadmap.getSourceSnapshotSha256().isBlank()) {
            return new String[]{"LEGACY_LINEAGE_MISSING", "This roadmap was generated under an earlier version without Phase 4 evaluation lineage. Replan or regenerate to align it."};
        }
        if (roadmap.getSourceConfigVersion() != null && gapAnalysis.configVersion() != null
                && !roadmap.getSourceConfigVersion().equals(gapAnalysis.configVersion())) {
            return new String[]{"CONFIG_CHANGED", String.format("Guidance scoring configuration updated from %s to %s.", roadmap.getSourceConfigVersion(), gapAnalysis.configVersion())};
        }
        if (gapAnalysis.inputSnapshotSha256() != null
                && !Objects.equals(roadmap.getSourceSnapshotSha256(), gapAnalysis.inputSnapshotSha256())) {
            return new String[]{"EVIDENCE_OR_INPUTS_CHANGED", "Your skill evidence, assessment, or career requirements have changed since this roadmap was generated."};
        }
        if (Boolean.TRUE.equals(gapAnalysis.isStale())) {
            return new String[]{"SOURCE_EVALUATION_STALE", "Your Phase 4 guidance evaluation is stale because underlying inputs changed. Re-run guidance evaluation and replan."};
        }
        return null;
    }

    private List<RoadmapDeferredGapResponse> resolvePersistedDeferredGaps(
            Roadmap roadmap, TargetGapAnalysisDto gapAnalysis) {
        String snapshotJson = roadmap.getSourceGapSnapshot();
        if (snapshotJson == null || snapshotJson.isBlank()) {
            return Collections.emptyList();
        }
        try {
            Map<String, Object> snapshot = objectMapper.readValue(snapshotJson, new TypeReference<>() {});
            Object rawDeferred = snapshot.get("deferredGaps");
            if (!(rawDeferred instanceof List<?> list) || list.isEmpty()) {
                return Collections.emptyList();
            }

            // Exclude skills that are currently closed (metSkills) or already have active uncompleted tasks
            Set<String> closedSkillIds = new HashSet<>();
            if (gapAnalysis != null && gapAnalysis.metSkills() != null) {
                for (var met : gapAnalysis.metSkills()) {
                    if (met != null && met.skillId() != null) {
                        closedSkillIds.add(met.skillId());
                    }
                }
            }
            Set<String> activeScheduledSkillIds = new HashSet<>();
            for (RoadmapPhase p : roadmap.getPhases()) {
                for (RoadmapMilestone m : p.getMilestones()) {
                    if (m.getSkill() != null && m.getSkill().getId() != null) {
                        boolean hasOpen = m.getTasks().stream()
                                .anyMatch(t -> t.getStatus() != RoadmapItemStatus.OBSOLETE
                                        && t.getStatus() != RoadmapItemStatus.COMPLETED);
                        if (hasOpen) {
                            activeScheduledSkillIds.add(m.getSkill().getId());
                        }
                    }
                }
            }

            Map<String, RoadmapDeferredGapResponse> deduped = new LinkedHashMap<>();
            for (Object entry : list) {
                if (!(entry instanceof Map<?, ?> m)) continue;
                String skillId = m.get("skillId") != null ? m.get("skillId").toString() : null;
                if (skillId == null || skillId.isBlank()) continue;
                if (closedSkillIds.contains(skillId) || activeScheduledSkillIds.contains(skillId)) continue;
                if (deduped.containsKey(skillId)) continue;

                Integer currentLevel = m.get("currentLevel") instanceof Number n ? n.intValue() : null;
                Integer requiredLevel = m.get("requiredLevel") instanceof Number n ? n.intValue() : null;
                Double estHours = m.get("estimatedHours") instanceof Number n ? n.doubleValue() : null;

                deduped.put(skillId, RoadmapDeferredGapResponse.builder()
                        .skillId(skillId)
                        .skillName(m.get("skillName") != null ? m.get("skillName").toString() : skillId)
                        .currentLevel(currentLevel)
                        .requiredLevel(requiredLevel)
                        .priority(m.get("priority") != null ? m.get("priority").toString() : "MEDIUM")
                        .estimatedHours(estHours)
                        .reason(m.get("reason") != null ? m.get("reason").toString() : "Deferred due to capacity limit.")
                        .build());
            }

            List<RoadmapDeferredGapResponse> sorted = new ArrayList<>(deduped.values());
            sorted.sort(Comparator
                    .comparingInt((RoadmapDeferredGapResponse g) -> prioritySortRank(g.getPriority()))
                    .thenComparing(g -> g.getSkillName() != null ? g.getSkillName() : "", String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(g -> g.getSkillId() != null ? g.getSkillId() : ""));
            return sorted;
        } catch (Exception ex) {
            log.warn("Failed to parse persisted deferred gaps for roadmap {}: {}", roadmap.getId(), ex.getMessage());
            return Collections.emptyList();
        }
    }

    private int prioritySortRank(String priority) {
        if (priority == null) return 3;
        return switch (priority.toUpperCase(Locale.ROOT)) {
            case "CRITICAL" -> 1;
            case "HIGH" -> 2;
            case "MEDIUM" -> 3;
            default -> 4;
        };
    }

    private String buildPhase4GapSnapshot(
            String careerId,
            TargetGapAnalysisDto gapAnalysis,
            List<RoadmapDeferredGapResponse> deferredGaps) {
        try {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("careerId", careerId);
            map.put("sourceEvaluationId", gapAnalysis.evaluationId());
            map.put("inputSnapshotSha256", gapAnalysis.inputSnapshotSha256());
            map.put("configVersion", gapAnalysis.configVersion());
            List<Map<String, Object>> gaps = new ArrayList<>();
            List<CareerReadinessEngine.SkillGapItem> all = new ArrayList<>();
            if (gapAnalysis.essentialGaps() != null) all.addAll(gapAnalysis.essentialGaps());
            if (gapAnalysis.supportingGaps() != null) all.addAll(gapAnalysis.supportingGaps());
            if (gapAnalysis.unassessedSkills() != null) all.addAll(gapAnalysis.unassessedSkills());
            for (CareerReadinessEngine.SkillGapItem g : all) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("skillId", g.skillId());
                item.put("currentLevel", g.effectiveProficiency()); // NULL preserved
                item.put("requiredLevel", g.requiredLevel());
                item.put("isEssential", g.isEssential());
                item.put("status", g.status() != null ? g.status().name() : null);
                gaps.add(item);
            }
            map.put("gaps", gaps);

            // Persist deduplicated, deterministically ordered deferred gaps
            Map<String, Map<String, Object>> dedupedDeferred = new LinkedHashMap<>();
            if (deferredGaps != null) {
                List<RoadmapDeferredGapResponse> sortedDeferred = new ArrayList<>(deferredGaps);
                sortedDeferred.sort(Comparator
                        .comparingInt((RoadmapDeferredGapResponse g) -> prioritySortRank(g.getPriority()))
                        .thenComparing(g -> g.getSkillName() != null ? g.getSkillName() : "", String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(g -> g.getSkillId() != null ? g.getSkillId() : ""));
                for (RoadmapDeferredGapResponse d : sortedDeferred) {
                    if (d == null || d.getSkillId() == null || dedupedDeferred.containsKey(d.getSkillId())) continue;
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("skillId", d.getSkillId());
                    item.put("skillName", d.getSkillName());
                    item.put("currentLevel", d.getCurrentLevel()); // NULL preserved
                    item.put("requiredLevel", d.getRequiredLevel());
                    item.put("priority", d.getPriority());
                    item.put("estimatedHours", d.getEstimatedHours());
                    item.put("reason", d.getReason());
                    dedupedDeferred.put(d.getSkillId(), item);
                }
            }
            map.put("deferredGaps", new ArrayList<>(dedupedDeferred.values()));
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{\"careerId\":\"" + careerId + "\"}";
        }
    }

    private String appendNote(String existing, String addition) {
        if (existing == null || existing.isBlank()) {
            return addition;
        }
        return existing.contains(addition) ? existing : existing + " | " + addition;
    }

    private RoadmapMilestoneResponse toMilestoneResponse(RoadmapMilestone milestone) {
        double totalHours = RoadmapGenerationEngine.round1(milestone.getTasks().stream().mapToDouble(RoadmapTask::getEstimatedHours).sum());
        double compHours = RoadmapGenerationEngine.round1(milestone.getTasks().stream()
                .filter(t -> t.getStatus() == RoadmapItemStatus.COMPLETED)
                .mapToDouble(RoadmapTask::getEstimatedHours).sum());
        int pct = totalHours > 0.0 ? (int) Math.round((compHours / totalHours) * 100) : 0;

        List<RoadmapTaskResponse> tasks = milestone.getTasks().stream()
                .map(t -> RoadmapTaskResponse.builder()
                        .id(t.getId())
                        .milestoneId(milestone.getId())
                        .taskOrder(t.getTaskOrder())
                        .taskType(t.getTaskType().name())
                        .title(t.getTitle())
                        .description(t.getDescription())
                        .estimatedHours(t.getEstimatedHours())
                        .plannedWeek(t.getPlannedWeek())
                        .status(t.getStatus().name())
                        .completedAt(t.getCompletedAt())
                        .note(t.getNote())
                        .build())
                .collect(Collectors.toList());

        return RoadmapMilestoneResponse.builder()
                .id(milestone.getId())
                .phaseId(milestone.getPhase().getId())
                .skillId(milestone.getSkill() != null ? milestone.getSkill().getId() : null)
                .skillName(milestone.getSkill() != null ? milestone.getSkill().getName() : null)
                .title(milestone.getTitle())
                .description(milestone.getDescription())
                .targetLevel(milestone.getTargetLevel())
                .priority(milestone.getPriority())
                .estimatedHours(totalHours)
                .completedHours(compHours)
                .startWeek(milestone.getStartWeek())
                .endWeek(milestone.getEndWeek())
                .status(milestone.getStatus().name())
                .completionPercentage(pct)
                .tasksCount(tasks.size())
                .completedTasksCount((int) tasks.stream().filter(t -> "COMPLETED".equals(t.getStatus())).count())
                .tasks(tasks)
                .build();
    }

    private List<String> parsePreferenceSignals(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    private String escapeJson(String raw) {
        if (raw == null) return "";
        return raw.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
