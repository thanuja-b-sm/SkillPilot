package com.skillpilot.entity.assessment;

/**
 * Explicit string-persisted enums for Phase 3 progressive assessment and orthogonal evidence.
 */
public enum AssessmentEnums {
    ;

    public enum InstrumentStatus { DRAFT, PUBLISHED, RETIRED }
    public enum AssessmentLevel { LEVEL_1, LEVEL_2 }
    public enum ConstructDomain { RIASEC, WORK_VALUE }
    public enum ResponseFormat { LIKERT_5, SINGLE_CHOICE }
    public enum ScoringDirection { POSITIVE, NEGATIVE }
    public enum TriggerType { LOW_COVERAGE_DIMENSION, TOP_DIMENSION_TIE, HIGH_AMBIGUITY_SPREAD }
    public enum SessionStatus { IN_PROGRESS, COMPLETED, ABANDONED, SUPERSEDED }

    // Orthogonal categorical evidence source (NOT an ordinal proficiency ranking)
    public enum SkillEvidenceSource {
        SELF_REPORT,
        COURSEWORK,
        PRACTICAL_ASSESSMENT,
        PROJECT,
        EMPLOYMENT,
        CERTIFICATION
    }

    // Orthogonal verification status (independent of proficiency and source)
    public enum VerificationStatus {
        UNVERIFIED,
        PARTIALLY_VERIFIED,
        VERIFIED
    }

    public enum EvidenceAuditAction {
        CREATED,
        UPDATED,
        VERIFICATION_CHANGED,
        ARCHIVED
    }
}
