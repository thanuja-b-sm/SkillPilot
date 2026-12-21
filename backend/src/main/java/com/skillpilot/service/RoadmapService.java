package com.skillpilot.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.ForbiddenException;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final UserSkillRepository userSkillRepository;
    private final SkillRepository skillRepository;
    private final SkillGapService skillGapService;
    private final RoadmapGenerationEngine roadmapGenerationEngine;
    private final ObjectMapper objectMapper;
    private final SkillPrerequisiteRepository prerequisiteRepository;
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
            UserSkillRepository userSkillRepository,
            SkillRepository skillRepository,
            SkillGapService skillGapService,
            RoadmapGenerationEngine roadmapGenerationEngine,
            ObjectMapper objectMapper,
            SkillPrerequisiteRepository prerequisiteRepository) {
        this.userTargetCareerRepository = userTargetCareerRepository;
        this.roadmapRepository = roadmapRepository;
        this.roadmapPhaseRepository = roadmapPhaseRepository;
        this.roadmapMilestoneRepository = roadmapMilestoneRepository;
        this.roadmapTaskRepository = roadmapTaskRepository;
        this.roadmapActivityRepository = roadmapActivityRepository;
        this.userRepository = userRepository;
        this.userSkillRepository = userSkillRepository;
        this.skillRepository = skillRepository;
        this.skillGapService = skillGapService;
        this.roadmapGenerationEngine = roadmapGenerationEngine;
        this.objectMapper = objectMapper;
        this.prerequisiteRepository = prerequisiteRepository;
    }

    // Overloaded constructor for legacy test compatibility
    public RoadmapService(
            UserTargetCareerRepository userTargetCareerRepository,
            RoadmapRepository roadmapRepository,
            RoadmapPhaseRepository roadmapPhaseRepository,
            RoadmapMilestoneRepository roadmapMilestoneRepository,
            RoadmapTaskRepository roadmapTaskRepository,
            RoadmapActivityRepository roadmapActivityRepository,
            UserRepository userRepository,
            UserSkillRepository userSkillRepository,
            SkillRepository skillRepository,
            SkillGapService skillGapService,
            RoadmapGenerationEngine roadmapGenerationEngine,
            ObjectMapper objectMapper) {
        this(userTargetCareerRepository, roadmapRepository, roadmapPhaseRepository,
             roadmapMilestoneRepository, roadmapTaskRepository, roadmapActivityRepository,
             userRepository, userSkillRepository, skillRepository, skillGapService,
             roadmapGenerationEngine, objectMapper, null);
    }

    @Transactional
    public CareerRoadmapResponse generateAndPersistRoadmap(String userId, Integer durationMonths, Integer weeklyHours) {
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

        // Persist user preferences
        user.setPreferredRoadmapDuration(duration);
        user.setWeeklyHoursAvailable(hours);
        userRepository.save(user);

        // Fetch authoritative Skill Gap Analysis
        SkillGapAnalysisResponse gapAnalysis = skillGapService.getSkillGapForTargetCareer(userId);

        // Archive any existing active roadmap
        Optional<Roadmap> existingActiveOpt = roadmapRepository.findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, RoadmapStatus.ACTIVE);
        existingActiveOpt.ifPresent(existing -> {
            existing.setStatus(RoadmapStatus.ARCHIVED);
            roadmapRepository.save(existing);
        });

        // Run deterministic generator
        CareerRoadmapResponse generated = roadmapGenerationEngine.generateRoadmap(career, gapAnalysis, duration, hours);

        // Map and persist new Roadmap entity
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
                .sourceGapSnapshot(buildCurrentGapSnapshot(career.getId(), gapAnalysis))
                .gapFingerprint(generated.getGapFingerprint())
                .adaptiveStatus("ON_TRACK")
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

        // Record activity
        recordActivity(savedRoadmap, null, RoadmapActivityType.ROADMAP_CREATED,
                String.format("{\"durationMonths\":%d,\"weeklyHours\":%d,\"plannedHours\":%.1f}",
                        duration, hours, generated.getPlannedHours()));

        if (analyticsService != null) {
            try {
                analyticsService.recordEvent(
                        com.skillpilot.service.analytics.ProductEventTaxonomy.ROADMAP_GENERATED,
                        userId,
                        "BACKEND",
                        "ROADMAP",
                        "ROADMAP",
                        savedRoadmap.getId(),
                        java.util.Map.of("careerId", career.getId(), "durationMonths", duration, "weeklyHours", hours),
                        null,
                        null
                );
            } catch (Exception ignored) {}
        }

        return buildAuthoritativeResponse(savedRoadmap, gapAnalysis);
    }

    @Transactional(readOnly = true)
    public CareerRoadmapResponse getRoadmapForUser(String userId) {
        UserTargetCareer targetCareer = userTargetCareerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("TargetCareer", "userId", userId));

        Optional<Roadmap> activeOpt = roadmapRepository.findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, RoadmapStatus.ACTIVE);
        if (activeOpt.isEmpty()) {
            throw new ResourceNotFoundException("Roadmap", "userId", userId);
        }

        Roadmap roadmap = activeOpt.get();
        SkillGapAnalysisResponse gapAnalysis = skillGapService.getSkillGapForTargetCareer(userId);
        return buildAuthoritativeResponse(roadmap, gapAnalysis);
    }

    @Transactional(readOnly = true)
    public CareerRoadmapResponse getRoadmapById(String userId, String roadmapId) {
        Roadmap roadmap = roadmapRepository.findById(roadmapId)
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap", "id", roadmapId));

        if (!roadmap.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You are not authorized to view this roadmap.");
        }

        SkillGapAnalysisResponse gapAnalysis = skillGapService.getSkillGapForTargetCareer(userId);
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
                    double weeklyCapacity = RoadmapGenerationEngine.round1(roadmap.getWeeklyHours() * 0.85);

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

        SkillGapAnalysisResponse gapAnalysis = skillGapService.getSkillGapForTargetCareer(userId);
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

        double weeklyCapacity = RoadmapGenerationEngine.round1(roadmap.getWeeklyHours() * 0.85);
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

        SkillGapAnalysisResponse gapAnalysis = skillGapService.getSkillGapForTargetCareer(userId);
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

        SkillGapAnalysisResponse gapAnalysis = skillGapService.getSkillGapForTargetCareer(userId);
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

        double weeklyCapacity = RoadmapGenerationEngine.round1(roadmap.getWeeklyHours() * 0.85);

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

        SkillGapAnalysisResponse gapAnalysis = skillGapService.getSkillGapForTargetCareer(userId);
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

        SkillGapAnalysisResponse currentGaps = skillGapService.getSkillGapForTargetCareer(userId);

        // Identify closed gaps (where currentLevel >= requiredLevel)
        Set<String> closedSkillIds = new HashSet<>();
        if (currentGaps != null && currentGaps.getRequirements() != null) {
            for (var req : currentGaps.getRequirements()) {
                if (req.getCurrentLevel() != null && req.getRequiredLevel() != null && req.getCurrentLevel() >= req.getRequiredLevel()) {
                    closedSkillIds.add(req.getSkillId());
                }
            }
        }

        int obsoletedTasksCount = 0;
        for (RoadmapPhase phase : roadmap.getPhases()) {
            for (RoadmapMilestone milestone : phase.getMilestones()) {
                if (milestone.getSkill() != null && closedSkillIds.contains(milestone.getSkill().getId())) {
                    for (RoadmapTask task : milestone.getTasks()) {
                        if (task.getStatus() != RoadmapItemStatus.COMPLETED && task.getStatus() != RoadmapItemStatus.OBSOLETE) {
                            task.setStatus(RoadmapItemStatus.OBSOLETE);
                            task.setNote("Gap closed by updated skill assessment evidence.");
                            roadmapTaskRepository.save(task);
                            obsoletedTasksCount++;
                        }
                    }
                }
            }
        }

        if (obsoletedTasksCount > 0) {
            recordActivity(roadmap, null, RoadmapActivityType.SKILL_EVIDENCE_CHANGED,
                    String.format("{\"action\":\"OBSOLETED_CLOSED_GAPS\",\"obsoletedTasks\":%d}", obsoletedTasksCount));
        }

        // Update gap fingerprint & snapshot
        String newFingerprint = roadmapGenerationEngine.calculateGapFingerprint(currentGaps);
        roadmap.setGapFingerprint(newFingerprint);
        roadmap.setSourceGapSnapshot(buildCurrentGapSnapshot(roadmap.getCareer().getId(), currentGaps));
        roadmap.setAdaptiveStatus("ADAPTED");
        roadmapRepository.save(roadmap);

        recordActivity(roadmap, null, RoadmapActivityType.TASK_REPLANNED,
                "{\"reason\":\"ADAPTIVE_REPLAN_EXECUTED\"}");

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

        SkillGapAnalysisResponse gapAnalysis = skillGapService.getSkillGapForTargetCareer(userId);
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
        CareerRoadmapResponse newRoadmap = generateAndPersistRoadmap(userId, duration, hours);

        Roadmap activeRoadmap = roadmapRepository.findById(newRoadmap.getId()).orElse(null);
        if (activeRoadmap != null) {
            recordActivity(activeRoadmap, null, RoadmapActivityType.ROADMAP_REGENERATED, "{}");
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

    private CareerRoadmapResponse buildAuthoritativeResponse(Roadmap roadmap, SkillGapAnalysisResponse gapAnalysis) {
        double totalPlannedHours = 0.0;
        double completedHours = 0.0;
        int totalTasks = 0;
        int completedTasks = 0;
        int totalMilestones = 0;
        int completedMilestones = 0;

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
                List<RoadmapTaskResponse> taskResponses = new ArrayList<>();

                for (RoadmapTask task : milestone.getTasks()) {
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

        // Weekly utilization & planning budget
        double weeklyCapacityHours = RoadmapGenerationEngine.round1(roadmap.getWeeklyHours() * 0.85);
        double planningBudgetHours = RoadmapGenerationEngine.round1(roadmap.getDurationWeeks() * roadmap.getWeeklyHours() * 0.85);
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

        // Expected planned hours from capacity buffer
        double expectedPlannedHours = RoadmapGenerationEngine.round1(Math.min(
                currentCalendarWeek * roadmap.getWeeklyHours() * 0.85,
                totalPlannedHours
        ));
        double hoursBehind = RoadmapGenerationEngine.round1(Math.max(0.0, expectedPlannedHours - completedHours));

        // Stale detection
        boolean isStale = false;
        String staleReason = null;

        User user = roadmap.getUser();
        UserTargetCareer currentTarget = userTargetCareerRepository.findByUserId(user.getId()).orElse(null);
        if (currentTarget == null || !currentTarget.getCareer().getId().equals(roadmap.getCareer().getId())) {
            isStale = true;
            staleReason = "Your target career has changed. This roadmap reflects a previous target.";
        } else if (user.getWeeklyHoursAvailable() != null && !user.getWeeklyHoursAvailable().equals(roadmap.getWeeklyHours())) {
            isStale = true;
            staleReason = String.format("Weekly capacity changed from %dh to %dh.", roadmap.getWeeklyHours(), user.getWeeklyHoursAvailable());
        } else if (user.getPreferredRoadmapDuration() != null && !user.getPreferredRoadmapDuration().equals(roadmap.getDurationMonths())) {
            isStale = true;
            staleReason = String.format("Preferred duration changed from %dm to %dm.", roadmap.getDurationMonths(), user.getPreferredRoadmapDuration());
        } else if (roadmap.getGapFingerprint() != null && gapAnalysis != null
                && !roadmap.getGapFingerprint().equals(roadmapGenerationEngine.calculateGapFingerprint(gapAnalysis))) {
            isStale = true;
            staleReason = "Your skill evidence or assessment ratings have changed since this plan was generated.";
        } else if (isGapSnapshotStale(roadmap.getSourceGapSnapshot(), gapAnalysis)) {
            isStale = true;
            staleReason = "Your skill evidence or assessment ratings have changed since this plan was generated.";
        }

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
                .onTrackStatus(onTrackStatus)
                .onTrackMessage(onTrackMessage)
                .currentCalendarWeek(currentCalendarWeek)
                .progressPercentage(progressPercentage)
                .totalMilestonesCount(totalMilestones)
                .completedMilestonesCount(completedMilestones)
                .totalTasksCount(totalTasks)
                .completedTasksCount(completedTasks)
                .deferredGapsCount(0)
                .phases(phaseResponses)
                .recentActivity(activityResponses)
                .overallTimeline(roadmap.getDurationMonths() + " Months Roadmap")
                .overallReadiness(gapAnalysis != null && gapAnalysis.getOverallReadiness() != null ? gapAnalysis.getOverallReadiness() : 0)
                .aiExplanation(null)
                .build();
    }

    private boolean isGapSnapshotStale(String snapshotJson, SkillGapAnalysisResponse currentGaps) {
        if (snapshotJson == null || currentGaps == null) return false;
        try {
            Map<String, Object> snapshot = objectMapper.readValue(snapshotJson, new TypeReference<>() {});
            List<Map<String, Object>> savedGaps = (List<Map<String, Object>>) snapshot.get("gaps");
            if (savedGaps == null) return false;

            Map<String, Integer> currentLevelMap = new HashMap<>();
            if (currentGaps.getRequirements() != null) {
                for (var r : currentGaps.getRequirements()) {
                    currentLevelMap.put(r.getSkillId(), r.getCurrentLevel());
                }
            }

            for (Map<String, Object> saved : savedGaps) {
                String skillId = (String) saved.get("skillId");
                Integer savedLevel = (Integer) saved.get("currentLevel");
                Integer currentLevel = currentLevelMap.get(skillId);

                if (!Objects.equals(savedLevel, currentLevel)) {
                    return true;
                }
            }
        } catch (Exception e) {
            log.warn("Failed to parse gap snapshot for stale check: {}", e.getMessage());
        }
        return false;
    }

    private String buildCurrentGapSnapshot(String careerId, SkillGapAnalysisResponse gapAnalysis) {
        try {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("careerId", careerId);
            List<Map<String, Object>> gaps = new ArrayList<>();
            if (gapAnalysis != null && gapAnalysis.getRequirements() != null) {
                for (var r : gapAnalysis.getRequirements()) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("skillId", r.getSkillId());
                    item.put("currentLevel", r.getCurrentLevel());
                    item.put("requiredLevel", r.getRequiredLevel());
                    gaps.add(item);
                }
            }
            map.put("gaps", gaps);
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{\"careerId\":\"" + careerId + "\"}";
        }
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

    private String escapeJson(String raw) {
        if (raw == null) return "";
        return raw.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
