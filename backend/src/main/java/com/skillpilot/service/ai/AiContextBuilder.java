package com.skillpilot.service.ai;

import com.skillpilot.dto.ai.*;
import com.skillpilot.dto.response.*;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.UserTargetCareer;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.UserTargetCareerRepository;
import com.skillpilot.service.*;
import com.skillpilot.service.guidance.Phase4GuidanceEvaluationService;
import com.skillpilot.service.market.MarketIntelligenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class AiContextBuilder {

    private final Phase4GuidanceEvaluationService guidanceEvaluationService;
    private final SkillGapService skillGapService;
    private final RoadmapService roadmapService;
    private final MarketIntelligenceService marketIntelligenceService;
    private final LearningResourceService learningResourceService;
    private final UserTargetCareerRepository userTargetCareerRepository;
    private final CareerRepository careerRepository;

    public CareerExplanationContext buildCareerExplanationContext(String userId, String careerId) {
        String targetCareerId = careerId;
        if (targetCareerId == null || targetCareerId.isBlank()) {
            Optional<UserTargetCareer> targetOpt = userTargetCareerRepository.findByUserId(userId);
            if (targetOpt.isPresent()) {
                targetCareerId = targetOpt.get().getCareer().getId();
            }
        }

        if (userId != null && !userId.isBlank() && targetCareerId != null) {
            try {
                var eval = guidanceEvaluationService.getCurrentForCareer(userId, targetCareerId);
                var suit = eval.detail().suitability();
                var read = eval.detail().readiness();
                Map<String, Integer> dims = new HashMap<>();
                if (suit.riasecAlignment() != null && suit.riasecAlignment().score() != null) {
                    dims.put("interests", suit.riasecAlignment().score().intValue());
                }
                if (suit.academicAlignment() != null && suit.academicAlignment().score() != null) {
                    dims.put("education", suit.academicAlignment().score().intValue());
                }
                if (read.conservativeFulfillmentScore() != null) {
                    dims.put("skillsProgress", read.conservativeFulfillmentScore().intValue());
                }
                List<String> metNames = read.metSkills() != null
                        ? read.metSkills().stream().map(m -> m.skillName()).toList()
                        : List.of();
                List<String> gapNames = read.gaps() != null
                        ? read.gaps().stream().map(g -> g.skillName()).toList()
                        : List.of();
                return CareerExplanationContext.builder()
                        .careerId(eval.entity().getCareer().getId())
                        .careerTitle(eval.careerTitle())
                        .fitScore(suit.score() != null ? suit.score().intValue() : null)
                        .fitLabel(suit.confidence() != null ? suit.confidence().name() : "INSUFFICIENT_EVIDENCE")
                        .confidence(suit.confidence() != null ? suit.confidence().name() : "INSUFFICIENT_EVIDENCE")
                        .dimensionScores(dims)
                        .strengths(metNames)
                        .limitingEvidence(suit.missingDimensions() != null ? suit.missingDimensions() : List.of())
                        .userInterests(List.of())
                        .educationAlignment(suit.academicAlignment() != null ? suit.academicAlignment().status().name() : "UNASSESSED")
                        .experienceRelevance("UNASSESSED")
                        .orientationAlignment(suit.riasecAlignment() != null ? suit.riasecAlignment().status() : "UNASSESSED")
                        .matchedSkills(metNames)
                        .missingSkills(gapNames)
                        .targetGoal("Phase 4 Career Guidance")
                        .build();
            } catch (Exception e) {
                log.debug("No Phase 4 evaluation found for user {} career {}: {}", userId, targetCareerId, e.getMessage());
            }
        }

        Career career = targetCareerId != null ? careerRepository.findById(targetCareerId).orElse(null) : null;
        String title = career != null ? career.getTitle() : "Target Career";

        return CareerExplanationContext.builder()
                .careerId(targetCareerId != null ? targetCareerId : "unavailable")
                .careerTitle(title)
                .fitScore(null)
                .fitLabel("INSUFFICIENT_DATA")
                .confidence("INSUFFICIENT_DATA")
                .dimensionScores(Collections.emptyMap())
                .strengths(List.of())
                .limitingEvidence(List.of("Insufficient verified assessment and profile evidence"))
                .userInterests(List.of())
                .educationAlignment("UNASSESSED")
                .experienceRelevance("UNASSESSED")
                .orientationAlignment("UNASSESSED")
                .matchedSkills(List.of())
                .missingSkills(List.of())
                .targetGoal("INSUFFICIENT_DATA")
                .build();
    }

    public SkillGapExplanationContext buildSkillGapExplanationContext(String userId, String careerId, String skillId) {
        SkillGapAnalysisResponse gapAnalysis = null;
        if (userId != null && !userId.isBlank()) {
            try {
                if (careerId != null && !careerId.isBlank()) {
                    gapAnalysis = skillGapService.getSkillGapForCareer(userId, careerId);
                } else {
                    gapAnalysis = skillGapService.getSkillGapForTargetCareer(userId);
                }
            } catch (Exception e) {
                log.warn("Could not retrieve skill gap for user {} career {}: {}", userId, careerId, e.getMessage());
            }
        }

        String targetCareerTitle = (gapAnalysis != null && gapAnalysis.getCareer() != null)
                ? gapAnalysis.getCareer().getTitle() : "Target Career";

        List<SkillRequirementGapResponse> reqs = (gapAnalysis != null && gapAnalysis.getRequirements() != null)
                ? gapAnalysis.getRequirements() : List.of();

        if (!reqs.isEmpty()) {
            final String targetSkillId = skillId;
            SkillRequirementGapResponse selectedGap = null;
            if (targetSkillId != null && !targetSkillId.isBlank()) {
                selectedGap = reqs.stream()
                        .filter(g -> g.getSkillId().equalsIgnoreCase(targetSkillId) || g.getSkillName().equalsIgnoreCase(targetSkillId))
                        .findFirst()
                        .orElse(null);
            }
            if (selectedGap == null) {
                selectedGap = reqs.get(0);
            }

            int currentLvl = selectedGap.getCurrentLevel() != null ? selectedGap.getCurrentLevel() : 0;
            int priorityVal = "CRITICAL".equalsIgnoreCase(selectedGap.getPriority()) ? 1
                    : "HIGH".equalsIgnoreCase(selectedGap.getPriority()) ? 2
                    : "MEDIUM".equalsIgnoreCase(selectedGap.getPriority()) ? 3 : 4;

            return SkillGapExplanationContext.builder()
                    .targetCareerTitle(targetCareerTitle)
                    .skillId(selectedGap.getSkillId())
                    .skillName(selectedGap.getSkillName())
                    .requiredLevel(selectedGap.getRequiredLevel())
                    .currentLevel(currentLvl)
                    .status(selectedGap.getStatus() != null ? selectedGap.getStatus() : "MISSING")
                    .priority(priorityVal)
                    .essentiality(Boolean.TRUE.equals(selectedGap.getIsEssential()) ? "ESSENTIAL" : "RECOMMENDED")
                    .prerequisites(selectedGap.getMissingPrerequisites() != null ? selectedGap.getMissingPrerequisites() : List.of())
                    .evidenceSource(selectedGap.getEvidenceSource() != null ? selectedGap.getEvidenceSource() : "SYSTEM_BENCHMARK")
                    .evidenceConfidence(selectedGap.getEvidenceConfidence() != null ? selectedGap.getEvidenceConfidence() : "MEDIUM")
                    .build();
        }

        return SkillGapExplanationContext.builder()
                .targetCareerTitle(targetCareerTitle)
                .skillId(skillId != null ? skillId : "unspecified")
                .skillName(skillId != null ? skillId : "UNAVAILABLE")
                .requiredLevel(null)
                .currentLevel(null)
                .status("UNASSESSED")
                .priority(null)
                .essentiality("UNAVAILABLE")
                .prerequisites(List.of())
                .evidenceSource("UNASSESSED")
                .evidenceConfidence("INSUFFICIENT_DATA")
                .build();
    }

    public RoadmapExplanationContext buildRoadmapExplanationContext(String userId) {
        CareerRoadmapResponse roadmap = null;
        if (userId != null && !userId.isBlank()) {
            try {
                roadmap = roadmapService.getRoadmapForUser(userId);
            } catch (Exception e) {
                log.warn("Could not retrieve roadmap for user {}: {}", userId, e.getMessage());
            }
        }

        if (roadmap != null && roadmap.getPhases() != null) {
            String targetCareer = roadmap.getCareerTitle();
            int readiness = roadmap.getOverallReadiness() != null ? roadmap.getOverallReadiness() : 0;
            int capacity = roadmap.getWeeklyHours() != null ? roadmap.getWeeklyHours() : 8;

            for (RoadmapPhaseResponse phase : roadmap.getPhases()) {
                if (phase.getMilestones() != null) {
                    for (RoadmapMilestoneResponse milestone : phase.getMilestones()) {
                        if (milestone.getTasks() != null) {
                            for (RoadmapTaskResponse task : milestone.getTasks()) {
                                if ("IN_PROGRESS".equalsIgnoreCase(task.getStatus()) || "READY".equalsIgnoreCase(task.getStatus()) || "NOT_STARTED".equalsIgnoreCase(task.getStatus())) {
                                    return RoadmapExplanationContext.builder()
                                            .targetCareerTitle(targetCareer)
                                            .currentFocusTaskTitle(task.getTitle())
                                            .nextBestAction("Execute task: " + task.getTitle())
                                            .milestoneTitle(milestone.getTitle())
                                            .milestoneOrder(task.getTaskOrder() != null ? task.getTaskOrder() : 1)
                                            .taskDependencies(List.of())
                                            .taskState(task.getStatus())
                                            .availableCapacityHours(capacity)
                                            .baselineReadiness(readiness)
                                            .estimatedHours(task.getEstimatedHours() != null ? task.getEstimatedHours().intValue() : 5)
                                            .build();
                                }
                            }
                        }
                    }
                }
            }
        }

        return RoadmapExplanationContext.builder()
                .targetCareerTitle("UNAVAILABLE")
                .currentFocusTaskTitle("No active roadmap initialized")
                .nextBestAction("Set a target career and weekly capacity to generate a personalized roadmap")
                .milestoneTitle("UNAVAILABLE")
                .milestoneOrder(null)
                .taskDependencies(List.of())
                .taskState("PENDING_INITIALIZATION")
                .availableCapacityHours(null)
                .baselineReadiness(null)
                .estimatedHours(null)
                .build();
    }

    public MarketExplanationContext buildMarketExplanationContext(String careerId, String geography) {
        String geo = (geography != null && !geography.isBlank()) ? geography.trim().toUpperCase(Locale.ROOT) : "US";
        CareerMarketProfileResponse profile = null;
        try {
            profile = marketIntelligenceService.getCareerMarketProfile(careerId, geo);
        } catch (Exception e) {
            log.warn("Could not retrieve market profile for career {} geo {}: {}", careerId, geo, e.getMessage());
        }

        if (profile != null) {
            Map<String, String> prov = new HashMap<>();
            if (profile.getMedianSalaryProvenance() != null) prov.put("salary", profile.getMedianSalaryProvenance());
            if (profile.getEmploymentProvenance() != null) prov.put("employment", profile.getEmploymentProvenance());
            if (profile.getProjectedGrowthProvenance() != null) prov.put("growth", profile.getProjectedGrowthProvenance());
            if (profile.getVacancyProvenance() != null) prov.put("vacancies", profile.getVacancyProvenance());

            String medSalary = profile.getMedianSalary() != null
                    ? String.format("%s %.0f", profile.getCurrency() != null ? profile.getCurrency() : "$", profile.getMedianSalary())
                    : "UNAVAILABLE";
            String emp = profile.getEmploymentCount() != null ? String.format("%.0f", profile.getEmploymentCount()) : "UNAVAILABLE";
            String growth = profile.getProjectedGrowthRate() != null ? String.format("%.1f%%", profile.getProjectedGrowthRate()) : "UNAVAILABLE";
            String openings = profile.getProjectedAnnualOpenings() != null ? String.format("%.0f", profile.getProjectedAnnualOpenings()) : "UNAVAILABLE";
            String vacancies = profile.getCurrentJobPostings() != null ? String.format("%.0f", profile.getCurrentJobPostings()) : "UNAVAILABLE";

            String releasePeriod = "UNAVAILABLE";
            if (profile.getSources() != null && !profile.getSources().isEmpty()
                    && profile.getSources().get(0).getRelease() != null
                    && !profile.getSources().get(0).getRelease().isBlank()) {
                releasePeriod = profile.getSources().get(0).getRelease();
            }

            return MarketExplanationContext.builder()
                    .careerTitle(profile.getCareerTitle())
                    .socCode("N/A")
                    .geography(profile.getGeography())
                    .medianSalaryUsd("US".equalsIgnoreCase(geo) ? medSalary : "UNAVAILABLE")
                    .medianSalaryLkr("LK".equalsIgnoreCase(geo) ? medSalary : "UNAVAILABLE")
                    .hourlyWageUsd("UNAVAILABLE")
                    .totalEmployment(emp)
                    .projectedGrowthPct(growth)
                    .projectedOpenings(openings)
                    .liveVacanciesAdzuna(vacancies)
                    .provenanceMap(prov)
                    .primarySource(profile.getPrimarySource() != null && !profile.getPrimarySource().isBlank() ? profile.getPrimarySource() : "UNAVAILABLE")
                    .period(releasePeriod)
                    .build();
        }

        Career career = careerRepository.findById(careerId).orElse(null);
        String title = career != null ? career.getTitle() : "Career";

        return MarketExplanationContext.builder()
                .careerTitle(title)
                .socCode("N/A")
                .geography(geo)
                .medianSalaryUsd("UNAVAILABLE")
                .medianSalaryLkr("UNAVAILABLE")
                .hourlyWageUsd("UNAVAILABLE")
                .totalEmployment("UNAVAILABLE")
                .projectedGrowthPct("UNAVAILABLE")
                .projectedOpenings("UNAVAILABLE")
                .liveVacanciesAdzuna("UNAVAILABLE")
                .provenanceMap(Map.of("all", "UNAVAILABLE"))
                .primarySource("UNAVAILABLE")
                .period("UNAVAILABLE")
                .build();
    }

    public ResourceGuidanceContext buildResourceGuidanceContext(String userId, String taskId, String skillId) {
        List<ResourceGuidanceContext.ResourceItem> items = new ArrayList<>();
        String skillOrTask = "Current Learning Focus";

        try {
            List<LearningResourceResponse> resources = Collections.emptyList();
            if (taskId != null && !taskId.isBlank()) {
                if (skillId != null && !skillId.isBlank()) {
                    learningResourceService.validateTaskSkillConsistency(userId, taskId, skillId);
                }
                resources = learningResourceService.getResourcesForTask(userId, taskId);
                skillOrTask = "Task: " + taskId;
            } else if (skillId != null && !skillId.isBlank()) {
                resources = learningResourceService.getResourcesForSkill(skillId, userId);
                skillOrTask = "Skill: " + skillId;
            }

            // Exclude archived/inactive resources, deterministic bounded window (max 5)
            List<LearningResourceResponse> eligible = resources.stream()
                    .filter(r -> r != null && "ACTIVE".equalsIgnoreCase(r.getStatus()))
                    .limit(5)
                    .toList();

            for (LearningResourceResponse r : eligible) {
                Integer durationHours = r.getEstimatedMinutes() != null
                        ? Math.max(1, (int) Math.round(r.getEstimatedMinutes() / 60.0))
                        : null;
                items.add(ResourceGuidanceContext.ResourceItem.builder()
                        .resourceId(r.getId())
                        .title(r.getTitle())
                        .provider(r.getProvider())
                        .url(r.getUrl())
                        .type(r.getResourceType() != null ? r.getResourceType() : "UNKNOWN")
                        .costTier(r.getAccessType() != null ? r.getAccessType() : "UNKNOWN")
                        .durationHours(durationHours)
                        .difficultyLevel(r.getDifficulty() != null ? r.getDifficulty() : "UNKNOWN")
                        .verificationStatus(r.getVerificationStatus() != null ? r.getVerificationStatus() : "UNVERIFIED")
                        .sourceAuthority(r.getSourceAuthority() != null ? r.getSourceAuthority() : "UNKNOWN")
                        .build());
            }
        } catch (Exception e) {
            log.warn("Could not retrieve resources for user {} task {} skill {}: {}", userId, taskId, skillId, e.getMessage());
        }

        String targetCareerTitle = "Target Career";
        if (userId != null && !userId.isBlank()) {
            Optional<UserTargetCareer> targetOpt = userTargetCareerRepository.findByUserId(userId);
            if (targetOpt.isPresent()) {
                targetCareerTitle = targetOpt.get().getCareer().getTitle();
            }
        }

        return ResourceGuidanceContext.builder()
                .targetCareerTitle(targetCareerTitle)
                .skillOrTaskTitle(skillOrTask)
                .availableResources(items)
                .build();
    }

    public CareerAssistantContext buildCareerAssistantContext(String userId, String question, List<CareerAssistantContext.ChatMessage> history) {
        String targetCareer = "Target Career";
        List<String> topMatches = new ArrayList<>();
        String currentFocus = "Foundations";
        List<String> skillGaps = new ArrayList<>();

        if (userId != null && !userId.isBlank()) {
            Optional<UserTargetCareer> targetOpt = userTargetCareerRepository.findByUserId(userId);
            if (targetOpt.isPresent()) {
                targetCareer = targetOpt.get().getCareer().getTitle();
            }

            try {
                var evals = guidanceEvaluationService.listCurrent(userId);
                for (int i = 0; i < Math.min(3, evals.size()); i++) {
                    var ev = evals.get(i);
                    var score = ev.entity().getSuitabilityScore();
                    var conf = ev.detail().suitability().confidence();
                    topMatches.add(String.format("%s (Match: %s, Confidence: %s)",
                            ev.careerTitle(), score != null ? score.toPlainString() : "Unavailable", conf));
                }
            } catch (Exception ignored) {}

            try {
                SkillGapAnalysisResponse gap = skillGapService.getSkillGapForTargetCareer(userId);
                if (gap != null && gap.getRequirements() != null) {
                    for (int i = 0; i < Math.min(4, gap.getRequirements().size()); i++) {
                        SkillRequirementGapResponse g = gap.getRequirements().get(i);
                        int cur = g.getCurrentLevel() != null ? g.getCurrentLevel() : 0;
                        skillGaps.add(String.format("%s (Current: L%d, Required: L%d, Status: %s)",
                                g.getSkillName(), cur, g.getRequiredLevel(), g.getStatus()));
                    }
                }
            } catch (Exception ignored) {}

            try {
                CareerRoadmapResponse rm = roadmapService.getRoadmapForUser(userId);
                if (rm != null && rm.getPhases() != null) {
                    outer: for (RoadmapPhaseResponse p : rm.getPhases()) {
                        if (p.getMilestones() != null) {
                            for (RoadmapMilestoneResponse m : p.getMilestones()) {
                                if (m.getTasks() != null) {
                                    for (RoadmapTaskResponse t : m.getTasks()) {
                                        if (!"COMPLETED".equalsIgnoreCase(t.getStatus())) {
                                            currentFocus = t.getTitle() + " in " + m.getTitle();
                                            break outer;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        List<CareerAssistantContext.ChatMessage> boundedHistory = (history != null && history.size() > 4)
                ? history.subList(history.size() - 4, history.size())
                : (history != null ? history : List.of());

        return CareerAssistantContext.builder()
                .targetCareerTitle(targetCareer)
                .topCareerMatches(topMatches)
                .currentFocusTask(currentFocus)
                .prominentSkillGaps(skillGaps)
                .userQuestion(question)
                .conversationHistory(boundedHistory)
                .build();
    }
}
