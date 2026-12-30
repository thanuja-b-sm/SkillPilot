package com.skillpilot.entity.guidance;

/**
 * Explicit string-persisted enums for Phase 4 Career Suitability & Readiness engines.
 */
public final class GuidanceEnums {
    private GuidanceEnums() {}

    public enum ConfigStatus { DRAFT, ACTIVE, SUPERSEDED }

    public enum SuitabilityConfidence { HIGH, MEDIUM, LOW, INSUFFICIENT_EVIDENCE }

    public enum AcademicAlignmentStatus {
        MATCHED,
        UNRELATED_FIELD,
        AMBIGUOUS_FIELD,
        STUDENT_FIELD_MISSING,
        CAREER_EDUCATION_PROFILE_MISSING
    }

    public enum ReadinessBand {
        UNAVAILABLE_NO_REQUIREMENTS,
        NO_SKILL_EVIDENCE,
        READY,
        APPROACHING_READY,
        DEVELOPING,
        EARLY_STAGE
    }

    public enum SkillGapStatus {
        UNASSESSED,
        BELOW_REQUIRED
    }

    public enum WorkValueReviewStatus {
        PENDING_REVIEW,
        APPROVED,
        REJECTED
    }
}
