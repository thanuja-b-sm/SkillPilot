package com.skillpilot.service;

import com.skillpilot.dto.guidance.Phase4Dtos.TargetGapAnalysisDto;
import com.skillpilot.service.guidance.CareerReadinessEngine;

import java.util.*;

/**
 * Deterministic personalization, preference-parsing, pacing, and feasibility helper
 * used inside {@link RoadmapGenerationEngine} (Adaptive Roadmap v7.0).
 *
 * ZERO AI dependency required: works identically when GEMINI_ENABLED=false.
 * NEVER coerces NULL/UNASSESSED student proficiency to 0 or BEGINNER.
 * NEVER treats desiredLevel as an existing skill proficiency.
 */
public final class RoadmapPersonalizationPlanner {

    public static final String LEVEL_BEGINNER = "BEGINNER";
    public static final String LEVEL_INTERMEDIATE = "INTERMEDIATE";
    public static final String LEVEL_ADVANCED = "ADVANCED";
    public static final String LEVEL_VERY_ADVANCED = "VERY_ADVANCED";
    public static final String LEVEL_UNASSESSED = "UNASSESSED";

    public static final String FEASIBILITY_REALISTIC = "REALISTIC";
    public static final String FEASIBILITY_STRETCHED = "STRETCHED";
    public static final String FEASIBILITY_NOT_FEASIBLE = "NOT_FEASIBLE";

    private static final Set<String> VALID_DESIRED_LEVELS = Set.of(
            LEVEL_BEGINNER, LEVEL_INTERMEDIATE, LEVEL_ADVANCED, LEVEL_VERY_ADVANCED
    );

    private RoadmapPersonalizationPlanner() {}

    public record StructuredPreferences(
            boolean handsOnFocus,
            boolean fundamentalsFirst,
            boolean emphasizeTesting,
            boolean avoidHeavyWeekdays,
            boolean jobReadyFocus,
            List<String> matchedSignals
    ) {}

    public record TaskMix(
            double learnRatio,
            double practiceRatio,
            double buildRatio,
            double reviewRatio,
            double maxTaskHours,
            double effortDepthMultiplier,
            boolean includeDeepValidation,
            String pacingProfile
    ) {}

    public record FeasibilityResult(
            String status, // REALISTIC, STRETCHED, NOT_FEASIBLE
            double estimatedRequiredHours,
            double planningBudgetHours,
            Integer suggestedDurationMonths,
            Integer suggestedWeeklyHours,
            String message
    ) {}

    public static String normalizeDesiredLevel(String raw) {
        if (raw == null || raw.isBlank()) {
            return LEVEL_INTERMEDIATE;
        }
        String norm = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        if (!VALID_DESIRED_LEVELS.contains(norm)) {
            throw new IllegalArgumentException(
                    "Invalid desired proficiency level '" + raw + "'. Allowed: BEGINNER, INTERMEDIATE, ADVANCED, VERY_ADVANCED.");
        }
        return norm;
    }

    /**
     * Derives an honest starting-level label from actual Phase 4 evidence.
     * Returns UNASSESSED if no skill evidence exists (never assumes BEGINNER).
     */
    public static String deriveStartingLevel(TargetGapAnalysisDto gapAnalysis) {
        if (gapAnalysis == null || !gapAnalysis.hasEvaluation()) {
            return LEVEL_UNASSESSED;
        }
        List<Integer> assessedLevels = new ArrayList<>();
        if (gapAnalysis.metSkills() != null) {
            for (CareerReadinessEngine.MetSkillItem m : gapAnalysis.metSkills()) {
                assessedLevels.add(m.effectiveProficiency());
            }
        }
        List<CareerReadinessEngine.SkillGapItem> gaps = new ArrayList<>();
        if (gapAnalysis.essentialGaps() != null) gaps.addAll(gapAnalysis.essentialGaps());
        if (gapAnalysis.supportingGaps() != null) gaps.addAll(gapAnalysis.supportingGaps());
        for (CareerReadinessEngine.SkillGapItem g : gaps) {
            if (g.effectiveProficiency() != null) {
                assessedLevels.add(g.effectiveProficiency());
            }
        }
        if (assessedLevels.isEmpty()) {
            return LEVEL_UNASSESSED;
        }
        double avg = assessedLevels.stream().mapToInt(Integer::intValue).average().orElse(0.0);
        if (avg < 2.0) return LEVEL_BEGINNER;
        if (avg < 3.25) return LEVEL_INTERMEDIATE;
        if (avg < 4.25) return LEVEL_ADVANCED;
        return LEVEL_VERY_ADVANCED;
    }

    /**
     * Computes target proficiency level for a requirement given the student's desired goal.
     * NEVER lowers an existing assessed proficiency; NEVER mutates Phase 4 data.
     */
    public static int resolveTargetLevel(int careerRequiredLevel, boolean isEssential, String desiredLevel) {
        String norm = normalizeDesiredLevel(desiredLevel);
        int req = Math.max(1, Math.min(5, careerRequiredLevel));
        return switch (norm) {
            case LEVEL_BEGINNER -> Math.min(req, 2);
            case LEVEL_INTERMEDIATE -> Math.min(Math.max(req, 2), 3);
            case LEVEL_ADVANCED -> Math.min(5, isEssential ? Math.max(req, 4) : req);
            case LEVEL_VERY_ADVANCED -> isEssential ? 5 : Math.min(5, Math.max(req, 4));
            default -> req;
        };
    }

    /**
     * Deterministically extracts structured planning preferences from optional free text.
     */
    public static StructuredPreferences parseInstructions(String instructions) {
        if (instructions == null || instructions.isBlank()) {
            return new StructuredPreferences(false, false, false, false, false, List.of());
        }
        String text = instructions.toLowerCase(Locale.ROOT);
        List<String> signals = new ArrayList<>();

        boolean handsOn = containsAny(text, "hands-on", "hands on", "practical", "project", "less reading", "no long reading", "build");
        if (handsOn) signals.add("HANDS_ON_PROJECTS");

        boolean fundamentals = containsAny(text, "fundamental", "beginner", "basic", "foundation", "from scratch", "core concept");
        if (fundamentals) signals.add("FUNDAMENTALS_FIRST");

        boolean testing = containsAny(text, "testing", "test", "qa", "quality", "unit test", "verification");
        if (testing) signals.add("EMPHASIZE_TESTING");

        boolean lightWeekdays = containsAny(text, "weekday", "university", "lecture", "class", "exam", "busy", "evening", "weekend");
        if (lightWeekdays) signals.add("LIGHT_WEEKDAY_CHUNKS");

        boolean jobReady = containsAny(text, "job-ready", "job ready", "interview", "portfolio", "employ", "career ready");
        if (jobReady) signals.add("JOB_READY_PORTFOLIO");

        return new StructuredPreferences(handsOn, fundamentals, testing, lightWeekdays, jobReady, signals);
    }

    /**
     * Determines materially distinct task mix, chunk sizing, and depth multiplier
     * from duration, weekly capacity, desired level, and parsed preferences.
     */
    public static TaskMix computeTaskMix(
            int durationMonths,
            int weeklyHours,
            double weeklyEffectiveCapacity,
            String desiredLevel,
            StructuredPreferences prefs) {

        String norm = normalizeDesiredLevel(desiredLevel);

        double learn;
        double practice;
        double build;
        double review;
        double depthMult;
        boolean deepValidation;
        String pacingProfile;

        if (durationMonths <= 3) {
            // Sprint: compact essential-first execution
            learn = 0.28;
            practice = 0.34;
            build = 0.26;
            review = 0.12;
            depthMult = 0.90;
            deepValidation = false;
            pacingProfile = weeklyHours >= 15 ? "INTENSIVE_SPRINT" : "FOCUSED_SPRINT";
        } else if (durationMonths <= 6) {
            // Balanced: practical project & validation integration
            learn = 0.25;
            practice = 0.30;
            build = 0.31;
            review = 0.14;
            depthMult = 1.00;
            deepValidation = true;
            pacingProfile = weeklyHours >= 15 ? "ACCELERATED_TRACK" : "STEADY_TRACK";
        } else {
            // Deep (12 months): deeper projects, consolidation, revision checkpoints
            learn = 0.22;
            practice = 0.26;
            build = 0.34;
            review = 0.18;
            depthMult = 1.20;
            deepValidation = true;
            pacingProfile = weeklyHours <= 5 ? "EXTENDED_LIGHT_TRACK" : "DEEP_MASTERY_TRACK";
        }

        // Apply desired-level depth scaling
        if (LEVEL_BEGINNER.equals(norm)) {
            learn += 0.06;
            build -= 0.06;
        } else if (LEVEL_ADVANCED.equals(norm)) {
            build += 0.05;
            learn -= 0.05;
            depthMult = RoadmapGenerationEngine.round1(depthMult * 1.10);
        } else if (LEVEL_VERY_ADVANCED.equals(norm)) {
            build += 0.07;
            review += 0.03;
            learn -= 0.10;
            depthMult = RoadmapGenerationEngine.round1(depthMult * 1.20);
        }

        // Apply deterministic natural-language preferences
        if (prefs.handsOnFocus()) {
            build += 0.10;
            practice += 0.05;
            learn = Math.max(0.10, learn - 0.15);
        }
        if (prefs.fundamentalsFirst()) {
            learn += 0.08;
            build = Math.max(0.12, build - 0.08);
        }
        if (prefs.emphasizeTesting() || prefs.jobReadyFocus()) {
            review += 0.05;
            practice = Math.max(0.15, practice - 0.05);
            deepValidation = true;
        }

        // Normalize ratios to sum cleanly to 1.0
        double sum = learn + practice + build + review;
        learn /= sum;
        practice /= sum;
        build /= sum;
        review /= sum;

        // Realistic task chunk sizing tied to capacity and weekday preference
        double maxTaskHours;
        if (weeklyEffectiveCapacity <= 4.0) {
            // Ensure ~2 balanced tasks can pack cleanly into each week instead of wasting 40%+ capacity
            maxTaskHours = Math.max(1.0, RoadmapGenerationEngine.round1(weeklyEffectiveCapacity / 2.0));
        } else if (prefs.avoidHeavyWeekdays()) {
            maxTaskHours = Math.min(weeklyEffectiveCapacity, 2.0);
        } else if (weeklyHours >= 20) {
            maxTaskHours = Math.min(weeklyEffectiveCapacity, 5.0);
        } else if (weeklyHours >= 12) {
            maxTaskHours = Math.min(weeklyEffectiveCapacity, 4.0);
        } else {
            maxTaskHours = Math.min(weeklyEffectiveCapacity, 3.0);
        }
        maxTaskHours = Math.max(1.0, RoadmapGenerationEngine.round1(maxTaskHours));

        return new TaskMix(learn, practice, build, review, maxTaskHours, depthMult, deepValidation, pacingProfile);
    }

    /**
     * Evaluates realistic feasibility against buffered planning budget.
     * REALISTIC:     required <= budget
     * STRETCHED:     budget < required <= budget * 1.25
     * NOT_FEASIBLE:  required > budget * 1.25
     */
    public static FeasibilityResult assessFeasibility(
            double estimatedRequiredHours,
            double planningBudgetHours,
            int durationMonths,
            int durationWeeks,
            int weeklyHours,
            double bufferRatio,
            String desiredLevel) {

        double req = RoadmapGenerationEngine.round1(estimatedRequiredHours);
        double budget = RoadmapGenerationEngine.round1(planningBudgetHours);

        if (req <= 0.0) {
            return new FeasibilityResult(
                    FEASIBILITY_REALISTIC, 0.0, budget, null, null,
                    "No remaining skill gaps were detected for your selected goal."
            );
        }

        if (req <= budget) {
            return new FeasibilityResult(
                    FEASIBILITY_REALISTIC, req, budget, null, null,
                    String.format("Estimated effort (%.1f hrs) fits comfortably within your %.1f hr planning budget for %s.",
                            req, budget, formatLevel(desiredLevel))
            );
        }

        double stretchedLimit = RoadmapGenerationEngine.round1(budget * 1.25);
        int suggestedHours = Math.min(60, Math.max(weeklyHours + 1,
                (int) Math.ceil(req / (durationWeeks * bufferRatio))));
        int suggestedMonths = durationMonths < 6 && req <= (24 * weeklyHours * bufferRatio) ? 6 : 12;

        if (req <= stretchedLimit) {
            return new FeasibilityResult(
                    FEASIBILITY_STRETCHED, req, budget, suggestedMonths, suggestedHours,
                    String.format("Ambitious pace: estimated effort (%.1f hrs) slightly exceeds your %.1f hr budget. Supporting skills may be deferred; consider %d hrs/wk or %d months for comfortable pacing.",
                            req, budget, suggestedHours, suggestedMonths)
            );
        }

        return new FeasibilityResult(
                FEASIBILITY_NOT_FEASIBLE, req, budget, suggestedMonths, suggestedHours,
                String.format("Current budget (%.1f hrs over %d months at %d hrs/wk) is insufficient for %s (~%.1f hrs required). Your requested goal was NOT lowered; consider %d months or ~%d hrs/wk.",
                        budget, durationMonths, weeklyHours, formatLevel(desiredLevel), req, suggestedMonths, suggestedHours)
        );
    }

    public static String buildRationale(
            String careerTitle,
            String startingLevel,
            String desiredLevel,
            int durationMonths,
            int weeklyHours,
            TaskMix mix,
            FeasibilityResult feasibility,
            StructuredPreferences prefs,
            int scheduledMilestones,
            int deferredCount,
            long provisionalSkillCount) {

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Built using %s (%s) for %s. ",
                RoadmapGenerationEngine.ALGORITHM_VERSION, mix.pacingProfile(), careerTitle));
        sb.append(String.format("Starting baseline: %s (from your actual Phase 4 snapshot; missing evidence stays UNASSESSED). ",
                formatLevel(startingLevel)));
        sb.append(String.format("Target outcome: %s over %d months at %d hrs/wk (max %.1f hrs per task). ",
                formatLevel(desiredLevel), durationMonths, weeklyHours, mix.maxTaskHours()));
        sb.append(String.format("Scheduled %d milestone(s)", scheduledMilestones));
        if (deferredCount > 0) {
            sb.append(String.format(" and deferred %d supporting skill(s) to protect feasibility", deferredCount));
        }
        sb.append(". ");
        sb.append("Feasibility: ").append(feasibility.status()).append(" — ").append(feasibility.message()).append(" ");
        if (!prefs.matchedSignals().isEmpty()) {
            sb.append("Applied preferences: ").append(String.join(", ", prefs.matchedSignals())).append(". ");
        }
        if (provisionalSkillCount > 0) {
            sb.append(String.format("Note: %d skill(s) rely on provisional or low-confidence effort estimates.", provisionalSkillCount));
        }
        return sb.toString().trim();
    }

    public static String formatLevel(String level) {
        if (level == null || level.isBlank()) return "Unspecified";
        return switch (level.toUpperCase(Locale.ROOT)) {
            case LEVEL_BEGINNER -> "Beginner";
            case LEVEL_INTERMEDIATE -> "Intermediate";
            case LEVEL_ADVANCED -> "Advanced";
            case LEVEL_VERY_ADVANCED -> "Very Advanced";
            case LEVEL_UNASSESSED -> "Unassessed";
            default -> level;
        };
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }
}
