package com.skillpilot.service.guidance;

import com.skillpilot.entity.guidance.GuidanceEnums;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * Pure deterministic Career Suitability Engine (suitability-v1).
 *
 * Strictly independent of skill evidence, verification status, readiness, V5, and AI/ML.
 * Interest is NOT skill proficiency; higher degree level is NOT automatically higher suitability.
 */
@Component
@RequiredArgsConstructor
public class CareerSuitabilityEngine {

    public static final String METHOD_VERSION = "suitability-v1";
    public static final String EXPLORATORY_NOTICE =
            "Exploratory alignment guidance based on self-reported interests and academic context; not a probability of career success.";
    public static final List<String> RIASEC_ORDER = List.of("R", "I", "A", "S", "E", "C");
    public static final List<String> WORK_VALUE_ORDER =
            List.of("AUTONOMY", "COLLABORATION", "STABILITY", "IMPACT", "CREATIVITY", "TECHNICAL_DEPTH");

    private final AcademicAliasDictionary aliasDictionary;

    public record SuitabilityConfig(
            BigDecimal riasecWeight,
            BigDecimal workValuesWeight,
            BigDecimal academicWeight,
            BigDecimal riasecWeightFloor,
            BigDecimal elevationWarningSpreadThreshold,
            String academicAliasVersion
    ) {}

    public record CareerEducationInput(String fieldOfStudy, String relevanceTier, double relevanceScore) {}

    public record CareerRiasecInput(
            String profileId,
            String sourceScale, // "ONET_1_7" or "NORMALIZED_0_100"
            Map<String, BigDecimal> rawScores
    ) {}

    public record RiasecDimensionResult(
            BigDecimal score,
            BigDecimal weight,
            int eligibleDimensions,
            int totalDimensions,
            String sourceScale,
            String status
    ) {}

    public record WorkValuesDimensionResult(
            BigDecimal score,
            BigDecimal weight,
            int eligibleValues,
            int totalValues,
            String status
    ) {}

    public record AcademicDimensionResult(
            BigDecimal score,
            BigDecimal weight,
            GuidanceEnums.AcademicAlignmentStatus status,
            String relevanceTier,
            String qualificationCompatibility,
            String matchedField
    ) {}

    public record SuitabilityResult(
            BigDecimal score,
            BigDecimal coveragePct,
            GuidanceEnums.SuitabilityConfidence confidence,
            boolean isExploratory,
            boolean elevationWarning,
            RiasecDimensionResult riasecAlignment,
            WorkValuesDimensionResult workValuesAlignment,
            AcademicDimensionResult academicAlignment,
            List<String> alignedSignals,
            List<String> mismatchSignals,
            List<String> missingDimensions,
            String notice
    ) {}

    public SuitabilityResult evaluate(
            SuitabilityConfig cfg,
            Map<String, BigDecimal> studentRiasec,
            Map<String, BigDecimal> studentWorkValues,
            String studentMajorFieldOfStudy,
            CareerRiasecInput careerRiasec,
            Map<String, BigDecimal> approvedCareerWorkValues,
            List<CareerEducationInput> careerEducationProfiles
    ) {
        List<String> alignedSignals = new ArrayList<>();
        List<String> mismatchSignals = new ArrayList<>();
        List<String> missingDimensions = new ArrayList<>();

        // --- 1. RIASEC Alignment ---
        RiasecDimensionResult riasecRes = evaluateRiasec(
                cfg, studentRiasec, careerRiasec, alignedSignals, mismatchSignals, missingDimensions);

        // Provisional elevation warning on student RIASEC profile (strict '<')
        boolean elevationWarning = computeElevationWarning(studentRiasec, cfg.elevationWarningSpreadThreshold());

        // --- 2. Work Values Alignment ---
        WorkValuesDimensionResult workValRes = evaluateWorkValues(
                cfg, studentWorkValues, approvedCareerWorkValues, alignedSignals, mismatchSignals, missingDimensions);

        // --- 3. Academic Field-of-Study Alignment (no degree-level bonus, no invented mismatch penalty) ---
        AcademicDimensionResult academicRes = evaluateAcademic(
                cfg, studentMajorFieldOfStudy, careerEducationProfiles, alignedSignals, mismatchSignals, missingDimensions);

        // --- 4. Dynamic renormalization over available (non-NULL) dimensions ---
        double activeWeightSum = 0.0;
        double weightedScoreSum = 0.0;
        double weightedCoverage = 0.0;

        if (riasecRes.score() != null) {
            double w = cfg.riasecWeight().doubleValue();
            activeWeightSum += w;
            weightedScoreSum += w * riasecRes.score().doubleValue();
            weightedCoverage += w * (riasecRes.eligibleDimensions() / 6.0);
        }
        if (workValRes.score() != null) {
            double w = cfg.workValuesWeight().doubleValue();
            activeWeightSum += w;
            weightedScoreSum += w * workValRes.score().doubleValue();
            weightedCoverage += w * (workValRes.eligibleValues() / 6.0);
        }
        if (academicRes.score() != null) {
            double w = cfg.academicWeight().doubleValue();
            activeWeightSum += w;
            weightedScoreSum += w * academicRes.score().doubleValue();
            weightedCoverage += w * 1.0;
        }

        BigDecimal overallScore = activeWeightSum > 0.0
                ? round2(weightedScoreSum / activeWeightSum)
                : null;
        BigDecimal coveragePct = round2(weightedCoverage * 100.0);

        GuidanceEnums.SuitabilityConfidence confidence;
        if (activeWeightSum <= 0.0) {
            confidence = GuidanceEnums.SuitabilityConfidence.INSUFFICIENT_EVIDENCE;
        } else if (riasecRes.score() != null && riasecRes.eligibleDimensions() >= 5
                && academicRes.score() != null && coveragePct.doubleValue() >= 70.0) {
            confidence = GuidanceEnums.SuitabilityConfidence.HIGH;
        } else if (coveragePct.doubleValue() >= 45.0
                && (riasecRes.score() != null || academicRes.score() != null)) {
            confidence = GuidanceEnums.SuitabilityConfidence.MEDIUM;
        } else {
            confidence = GuidanceEnums.SuitabilityConfidence.LOW;
        }

        return new SuitabilityResult(
                overallScore,
                coveragePct,
                confidence,
                true,
                elevationWarning,
                riasecRes,
                workValRes,
                academicRes,
                alignedSignals,
                mismatchSignals,
                missingDimensions,
                EXPLORATORY_NOTICE
        );
    }

    private RiasecDimensionResult evaluateRiasec(
            SuitabilityConfig cfg,
            Map<String, BigDecimal> studentRiasec,
            CareerRiasecInput careerRiasec,
            List<String> aligned,
            List<String> mismatches,
            List<String> missing
    ) {
        if (careerRiasec == null || careerRiasec.rawScores() == null || careerRiasec.rawScores().isEmpty()) {
            missing.add("riasecAlignment: career RIASEC profile pending curation/approval");
            return new RiasecDimensionResult(null, cfg.riasecWeight(), 0, 6, null, "UNAVAILABLE_NO_CAREER_PROFILE");
        }
        if (studentRiasec == null || studentRiasec.isEmpty()) {
            missing.add("riasecAlignment: complete Level 1 discovery assessment");
            return new RiasecDimensionResult(null, cfg.riasecWeight(), 0, 6, normalizeScaleLabel(careerRiasec.sourceScale()), "UNAVAILABLE_NO_STUDENT_PROFILE");
        }

        double floor = cfg.riasecWeightFloor().doubleValue();
        boolean isOnet1to7 = "ONET_1_7".equalsIgnoreCase(careerRiasec.sourceScale());
        double weightSum = 0.0;
        double weightedSimSum = 0.0;
        int eligible = 0;

        for (String dim : RIASEC_ORDER) {
            BigDecimal uVal = studentRiasec.get(dim);
            BigDecimal cRaw = careerRiasec.rawScores().get(dim);
            if (uVal == null || cRaw == null) continue;

            double u = clamp(uVal.doubleValue(), 0.0, 100.0);
            double c = isOnet1to7 ? normalizeOnet1To7(cRaw.doubleValue()) : clamp(cRaw.doubleValue(), 0.0, 100.0);
            double sim = Math.max(0.0, 100.0 - Math.abs(u - c));
            double w = Math.max(floor, c);

            weightSum += w;
            weightedSimSum += w * sim;
            eligible++;

            if (sim >= 75.0) {
                aligned.add("RIASEC " + dim + " aligned");
            } else if (sim < 50.0) {
                mismatches.add("RIASEC " + dim + " mismatch");
            }
        }

        if (eligible < 3 || weightSum <= 0.0) {
            missing.add("riasecAlignment: fewer than 3 eligible RIASEC dimensions (" + eligible + "/6)");
            return new RiasecDimensionResult(null, cfg.riasecWeight(), eligible, 6,
                    normalizeScaleLabel(careerRiasec.sourceScale()), "UNAVAILABLE_INSUFFICIENT_DIMENSIONS");
        }

        return new RiasecDimensionResult(
                round2(weightedSimSum / weightSum),
                cfg.riasecWeight(),
                eligible,
                6,
                normalizeScaleLabel(careerRiasec.sourceScale()),
                "AVAILABLE"
        );
    }

    private WorkValuesDimensionResult evaluateWorkValues(
            SuitabilityConfig cfg,
            Map<String, BigDecimal> studentWorkValues,
            Map<String, BigDecimal> careerWorkValues,
            List<String> aligned,
            List<String> mismatches,
            List<String> missing
    ) {
        if (careerWorkValues == null || careerWorkValues.isEmpty()) {
            missing.add("workValuesAlignment: career work-value profile not curated");
            return new WorkValuesDimensionResult(null, cfg.workValuesWeight(), 0, 6, "UNAVAILABLE_NO_CAREER_PROFILE");
        }
        if (studentWorkValues == null || studentWorkValues.isEmpty()) {
            missing.add("workValuesAlignment: complete Level 1 discovery work values");
            return new WorkValuesDimensionResult(null, cfg.workValuesWeight(), 0, 6, "UNAVAILABLE_NO_STUDENT_PROFILE");
        }

        double simSum = 0.0;
        int eligible = 0;
        for (String key : WORK_VALUE_ORDER) {
            BigDecimal uVal = studentWorkValues.get(key);
            BigDecimal cVal = careerWorkValues.get(key);
            if (uVal == null || cVal == null) continue;
            double sim = Math.max(0.0, 100.0 - Math.abs(clamp(uVal.doubleValue(), 0.0, 100.0) - clamp(cVal.doubleValue(), 0.0, 100.0)));
            simSum += sim;
            eligible++;
            if (sim >= 75.0) aligned.add("Work value " + key + " aligned");
            else if (sim < 50.0) mismatches.add("Work value " + key + " mismatch");
        }

        if (eligible < 2) {
            missing.add("workValuesAlignment: fewer than 2 matched work values (" + eligible + "/6)");
            return new WorkValuesDimensionResult(null, cfg.workValuesWeight(), eligible, 6, "UNAVAILABLE_INSUFFICIENT_VALUES");
        }

        return new WorkValuesDimensionResult(
                round2(simSum / eligible),
                cfg.workValuesWeight(),
                eligible,
                6,
                "AVAILABLE"
        );
    }

    private AcademicDimensionResult evaluateAcademic(
            SuitabilityConfig cfg,
            String studentMajor,
            List<CareerEducationInput> careerEducationProfiles,
            List<String> aligned,
            List<String> mismatches,
            List<String> missing
    ) {
        String qualCompat = "NOT_EVALUATED_NO_CAREER_REQUIREMENT";
        if (studentMajor == null || studentMajor.isBlank()) {
            missing.add("academicAlignment: student major/field of study not recorded");
            return new AcademicDimensionResult(null, cfg.academicWeight(),
                    GuidanceEnums.AcademicAlignmentStatus.STUDENT_FIELD_MISSING, null, qualCompat, null);
        }

        var studentResolved = aliasDictionary.resolve(studentMajor);
        if (studentResolved.ambiguous()) {
            missing.add("academicAlignment: field of study '" + studentMajor.trim() + "' is too broad/ambiguous for automatic matching");
            return new AcademicDimensionResult(null, cfg.academicWeight(),
                    GuidanceEnums.AcademicAlignmentStatus.AMBIGUOUS_FIELD, null, qualCompat, null);
        }

        if (careerEducationProfiles == null || careerEducationProfiles.isEmpty()) {
            missing.add("academicAlignment: career education profile not curated");
            return new AcademicDimensionResult(null, cfg.academicWeight(),
                    GuidanceEnums.AcademicAlignmentStatus.CAREER_EDUCATION_PROFILE_MISSING, null, qualCompat, null);
        }

        CareerEducationInput best = null;
        for (CareerEducationInput profile : careerEducationProfiles) {
            if (profile == null || profile.fieldOfStudy() == null) continue;
            var profResolved = aliasDictionary.resolve(profile.fieldOfStudy());
            if (!profResolved.ambiguous() && profResolved.canonicalKey() != null
                    && profResolved.canonicalKey().equals(studentResolved.canonicalKey())) {
                if (best == null || profile.relevanceScore() > best.relevanceScore()) {
                    best = profile;
                }
            }
        }

        if (best == null) {
            mismatches.add("Field of study '" + studentMajor.trim() + "' is outside mapped fields for this career");
            missing.add("academicAlignment: no mapped field equivalence (UNRELATED_FIELD; no invented penalty)");
            return new AcademicDimensionResult(null, cfg.academicWeight(),
                    GuidanceEnums.AcademicAlignmentStatus.UNRELATED_FIELD, null, qualCompat, null);
        }

        BigDecimal score = round2(clamp(best.relevanceScore() * 100.0, 0.0, 100.0));
        if ("PRIMARY".equalsIgnoreCase(best.relevanceTier()) || "TRANSFERABLE".equalsIgnoreCase(best.relevanceTier())) {
            aligned.add(best.fieldOfStudy() + " (" + best.relevanceTier() + ")");
        }
        return new AcademicDimensionResult(score, cfg.academicWeight(),
                GuidanceEnums.AcademicAlignmentStatus.MATCHED, best.relevanceTier(), qualCompat, best.fieldOfStudy());
    }

    public static double normalizeOnet1To7(double raw) {
        return clamp(((raw - 1.0) / 6.0) * 100.0, 0.0, 100.0);
    }

    static boolean computeElevationWarning(Map<String, BigDecimal> studentRiasec, BigDecimal threshold) {
        if (studentRiasec == null || threshold == null) return false;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        int count = 0;
        for (String dim : RIASEC_ORDER) {
            BigDecimal v = studentRiasec.get(dim);
            if (v == null) continue;
            double d = v.doubleValue();
            if (d < min) min = d;
            if (d > max) max = d;
            count++;
        }
        if (count < 4) return false;
        // Strict '<' against provisional configurable threshold (9.99 -> true, 10.00 -> false, 10.01 -> false)
        return (max - min) < threshold.doubleValue();
    }

    private static String normalizeScaleLabel(String scale) {
        return "ONET_1_7".equalsIgnoreCase(scale) ? "ONET_1_7_NORMALIZED" : "NORMALIZED_0_100";
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static BigDecimal round2(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }
}
