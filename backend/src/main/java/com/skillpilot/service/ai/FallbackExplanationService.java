package com.skillpilot.service.ai;

import com.skillpilot.dto.ai.*;
import com.skillpilot.dto.response.*;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class FallbackExplanationService {

    public AiCareerExplanationResponse getCareerFallback(String careerTitle, Integer matchScore, List<String> keyStrengths, List<String> keyGaps) {
        int score = matchScore != null ? matchScore : 0;
        String strengthsText = (keyStrengths != null && !keyStrengths.isEmpty())
                ? String.join(", ", keyStrengths)
                : "the profile evidence supplied so far";
        String gapsText = (keyGaps != null && !keyGaps.isEmpty())
                ? String.join(", ", keyGaps)
                : "specialized technical requirements";

        String summary = String.format("System Summary: %s is calculated at %d%% match alignment based on your current assessment.", careerTitle, score);
        String explanation = String.format("Your strongest aligned competencies include %s. Addressing development areas in %s will accelerate your career readiness score.", strengthsText, gapsText);

        List<String> focus = (keyGaps != null && !keyGaps.isEmpty())
                ? new ArrayList<>(keyGaps.stream().limit(2).toList())
                : new ArrayList<>();

        return AiCareerExplanationResponse.builder()
                .careerTitle(careerTitle)
                .matchScore(score)
                .summary(summary)
                .explanation(explanation)
                .focusAreas(focus)
                .source("system-calculated")
                .build();
    }

    public AiSkillGapExplanationResponse getSkillGapFallback(String careerTitle, Integer readinessScore, List<String> missingSkills) {
        int readiness = readinessScore != null ? readinessScore : 0;
        String gapsText = (missingSkills != null && !missingSkills.isEmpty())
                ? String.join(", ", missingSkills)
                : "no missing skills are recorded";

        String summary = String.format("System Summary: Current readiness for %s is calculated at %d%%.", careerTitle, readiness);
        String explanation = String.format("The primary skill gaps requiring attention include %s. Systematic development through structured milestones will progressively elevate your readiness.", gapsText);

        List<String> priorityGaps = (missingSkills != null && !missingSkills.isEmpty())
                ? missingSkills.stream().limit(3).toList()
                : List.of();

        return AiSkillGapExplanationResponse.builder()
                .careerTitle(careerTitle)
                .readinessScore(readiness)
                .summary(summary)
                .explanation(explanation)
                .priorityGaps(priorityGaps)
                .source("system-calculated")
                .build();
    }

    public AiRoadmapExplanationResponse getRoadmapFallback(String careerTitle, String overallTimeline, Integer overallReadiness, List<String> phaseTitles) {
        int readiness = overallReadiness != null ? overallReadiness : 0;
        String timeline = overallTimeline != null ? overallTimeline : "6 Months";

        String summary = String.format("System Summary: Milestone plan tailored for %s across %s (%d%% Baseline Readiness).", careerTitle, timeline, readiness);
        String explanation = phaseTitles != null && !phaseTitles.isEmpty()
                ? "The roadmap prioritizes the supplied development stages in sequence. Progress is tracked separately from this explanation."
                : "No roadmap stages were supplied for explanation.";

        List<String> highlights = (phaseTitles != null && !phaseTitles.isEmpty())
                ? phaseTitles.stream().limit(4).toList()
                : List.of();

        return AiRoadmapExplanationResponse.builder()
                .careerTitle(careerTitle)
                .overallTimeline(timeline)
                .overallReadiness(readiness)
                .summary(summary)
                .explanation(explanation)
                .stageHighlights(highlights)
                .source("system-calculated")
                .build();
    }

    // ==========================================
    // Phase 11 Structured Fallbacks
    // ==========================================

    public AiStructuredResponse getCareerStructuredFallback(CareerExplanationContext ctx) {
        String strengths = (ctx.getStrengths() != null && !ctx.getStrengths().isEmpty())
                ? String.join(", ", ctx.getStrengths()) : "initial skills profile";
        String gaps = (ctx.getLimitingEvidence() != null && !ctx.getLimitingEvidence().isEmpty())
                ? String.join(", ", ctx.getLimitingEvidence()) : "specialized technical depth";

        return AiStructuredResponse.builder()
                .title("Deterministic Match Explanation: " + ctx.getCareerTitle())
                .summary(String.format("Calculated at %d%% (%s) alignment based on current deterministic evidence.", ctx.getFitScore(), ctx.getFitLabel()))
                .keyPoints(List.of(
                        "Strengths supporting fit: " + strengths,
                        "Key limiting factors: " + gaps,
                        "Confidence rating: " + ctx.getConfidence()
                ))
                .nextStep("Explore specific skill gap diagnostics or review roadmap milestones.")
                .limitations(List.of("Explanation derived from system benchmarks while AI layer is unavailable."))
                .groundedFacts(List.of(
                        "Fit Score: " + ctx.getFitScore() + "%",
                        "Fit Label: " + ctx.getFitLabel(),
                        "Confidence: " + ctx.getConfidence()
                ))
                .source("DETERMINISTIC_FALLBACK")
                .providerStatus("FALLBACK")
                .promptVersion(PromptTemplateRegistry.VERSION_CAREER_EXPLANATION)
                .build();
    }

    public AiStructuredResponse getSkillGapStructuredFallback(SkillGapExplanationContext ctx) {
        String currentLabel = ctx.getCurrentLevel() != null ? "Level " + ctx.getCurrentLevel() : "Unassessed";
        String requiredLabel = ctx.getRequiredLevel() != null ? "Level " + ctx.getRequiredLevel() : "Unavailable";
        String priorityLabel = ctx.getPriority() != null ? String.valueOf(ctx.getPriority()) : "Unspecified";
        String statusLabel = ctx.getStatus() != null && !ctx.getStatus().isBlank() ? ctx.getStatus() : "UNASSESSED";

        return AiStructuredResponse.builder()
                .title("Diagnostic Gap Summary: " + ctx.getSkillName())
                .summary(String.format("%s required for %s vs current %s (Status: %s, Priority: %s).",
                        requiredLabel, ctx.getTargetCareerTitle(), currentLabel, statusLabel, priorityLabel))
                .keyPoints(List.of(
                        "Essentiality: " + ctx.getEssentiality(),
                        "Prerequisites: " + (ctx.getPrerequisites() == null || ctx.getPrerequisites().isEmpty() ? "None specified" : String.join(", ", ctx.getPrerequisites())),
                        "Evidence Source: " + ctx.getEvidenceSource()
                ))
                .nextStep("Target this skill in your adaptive roadmap tasks to elevate proficiency.")
                .limitations(List.of("Fallback deterministic diagnostic generated without generative LLM."))
                .groundedFacts(List.of(
                        "Required: " + requiredLabel,
                        "Current: " + currentLabel,
                        "Status: " + statusLabel
                ))
                .source("DETERMINISTIC_FALLBACK")
                .providerStatus("FALLBACK")
                .promptVersion(PromptTemplateRegistry.VERSION_SKILL_GAP_EXPLANATION)
                .build();
    }

    public AiStructuredResponse getRoadmapStructuredFallback(RoadmapExplanationContext ctx) {
        return AiStructuredResponse.builder()
                .title("Focus Task: " + ctx.getCurrentFocusTaskTitle())
                .summary(String.format("Scheduled within milestone '%s' (Order %d) toward %s.",
                        ctx.getMilestoneTitle(), ctx.getMilestoneOrder(), ctx.getTargetCareerTitle()))
                .keyPoints(List.of(
                        "Estimated effort: " + ctx.getEstimatedHours() + " hours",
                        "Weekly study capacity: " + ctx.getAvailableCapacityHours() + " hours",
                        "Task status: " + ctx.getTaskState()
                ))
                .nextStep(ctx.getNextBestAction())
                .limitations(List.of("Prioritization derived directly from SkillPilot deterministic roadmap scheduling."))
                .groundedFacts(List.of(
                        "Milestone: " + ctx.getMilestoneTitle(),
                        "Effort: " + ctx.getEstimatedHours() + "h",
                        "Status: " + ctx.getTaskState()
                ))
                .source("DETERMINISTIC_FALLBACK")
                .providerStatus("FALLBACK")
                .promptVersion(PromptTemplateRegistry.VERSION_ROADMAP_EXPLANATION)
                .build();
    }

    public AiStructuredResponse getMarketStructuredFallback(MarketExplanationContext ctx) {
        return AiStructuredResponse.builder()
                .title("Market Overview: " + ctx.getCareerTitle() + " (" + ctx.getGeography() + ")")
                .summary(String.format("Published data from %s (%s). Median Salary: %s; Growth: %s.",
                        ctx.getPrimarySource(), ctx.getPeriod(), ctx.getMedianSalaryUsd(), ctx.getProjectedGrowthPct()))
                .keyPoints(List.of(
                        "Total Employment: " + ctx.getTotalEmployment(),
                        "Annual Projected Openings: " + ctx.getProjectedOpenings(),
                        "Live Vacancies: " + ctx.getLiveVacanciesAdzuna()
                ))
                .nextStep("Align roadmap milestones with verified labor market demand indicators.")
                .limitations(List.of("Metrics reflect official survey observations and statistical projections, not individual guarantees."))
                .groundedFacts(List.of(
                        "Source: " + ctx.getPrimarySource(),
                        "Period: " + ctx.getPeriod(),
                        "Geography: " + ctx.getGeography()
                ))
                .source("DETERMINISTIC_FALLBACK")
                .providerStatus("FALLBACK")
                .promptVersion(PromptTemplateRegistry.VERSION_MARKET_EXPLANATION)
                .build();
    }

    public AiStructuredResponse getResourceStructuredFallback(ResourceGuidanceContext ctx) {
        List<String> keyPoints = new ArrayList<>();
        if (ctx.getAvailableResources() != null && !ctx.getAvailableResources().isEmpty()) {
            for (ResourceGuidanceContext.ResourceItem r : ctx.getAvailableResources()) {
                keyPoints.add(String.format("%s (%s - %s, %s)", r.getTitle(), r.getProvider(), r.getCostTier(), r.getDifficultyLevel()));
            }
        } else {
            keyPoints.add("No verified learning resources currently indexed for this focus.");
        }

        String nextStep = (ctx.getAvailableResources() != null && !ctx.getAvailableResources().isEmpty())
                ? "Start with the primary resource using the verified resource link."
                : "Check back as new verified resources are continuously indexed.";

        return AiStructuredResponse.builder()
                .title("Resource Guidance: " + ctx.getSkillOrTaskTitle())
                .summary(String.format("Evaluated %d verified catalog resource(s) for %s.",
                        ctx.getAvailableResources() != null ? ctx.getAvailableResources().size() : 0, ctx.getTargetCareerTitle()))
                .keyPoints(keyPoints)
                .nextStep(nextStep)
                .limitations(List.of("Only verified resources from the SkillPilot catalog are presented."))
                .groundedFacts(List.of(
                        "Catalog Resources: " + (ctx.getAvailableResources() != null ? ctx.getAvailableResources().size() : 0)
                ))
                .source("DETERMINISTIC_FALLBACK")
                .providerStatus("FALLBACK")
                .promptVersion(PromptTemplateRegistry.VERSION_RESOURCE_GUIDANCE)
                .build();
    }

    public AiStructuredResponse getAssistantStructuredFallback(CareerAssistantContext ctx) {
        String answer = String.format("Based on your SkillPilot records, your target career is %s, and your current learning focus is %s.",
                ctx.getTargetCareerTitle(), ctx.getCurrentFocusTask());

        return AiStructuredResponse.builder()
                .title("SkillPilot Profile Status")
                .summary(answer)
                .keyPoints(List.of(
                        "Target: " + ctx.getTargetCareerTitle(),
                        "Top Matches: " + (ctx.getTopCareerMatches().isEmpty() ? "None calculated yet" : String.join(", ", ctx.getTopCareerMatches())),
                        "Active Focus: " + ctx.getCurrentFocusTask()
                ))
                .nextStep("Continue following your milestone roadmap or take assessments to refine recommendations.")
                .limitations(List.of("Automated deterministic profile summary while AI assistant is in fallback mode."))
                .groundedFacts(List.of(
                        "Target Career: " + ctx.getTargetCareerTitle(),
                        "Focus: " + ctx.getCurrentFocusTask()
                ))
                .source("DETERMINISTIC_FALLBACK")
                .providerStatus("FALLBACK")
                .promptVersion(PromptTemplateRegistry.VERSION_CAREER_ASSISTANT)
                .build();
    }
}
