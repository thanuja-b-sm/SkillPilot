package com.skillpilot.entity.okb;

public enum OkbEnums {
    ;

    public enum ReleaseImportStatus {
        PENDING,
        IMPORTING,
        COMPLETED,
        FAILED,
        SUPERSEDED
    }

    public enum RawResolutionStatus {
        PENDING,
        CANONICALIZED,
        IDENTICAL_DUPLICATE,
        CONFLICT_QUARANTINED
    }

    public enum ConceptKind {
        SKILL,
        KNOWLEDGE,
        UNSPECIFIED
    }

    public enum OccConceptRelationType {
        ESSENTIAL,
        OPTIONAL,
        UNSPECIFIED
    }

    public enum MappingType {
        DIRECT,
        ONE_TO_MANY,
        MANY_TO_ONE,
        COMPOSITE
    }

    public enum MappingConfidence {
        HIGH,
        MEDIUM,
        LOW
    }

    public enum ReviewStatus {
        PENDING_REVIEW,
        APPROVED,
        SUPERSEDED,
        WITHDRAWN,
        REJECTED
    }

    public enum RiasecDerivationMethod {
        DIRECT_SOURCE,
        SINGLE_PRIMARY_DESIGNATED,
        EXPERT_CURATED_COMPOSITE
    }

    public enum PublicationStatus {
        DRAFT,
        PENDING_REVIEW,
        APPROVED,
        PUBLISHED,
        WITHDRAWN,
        SUPERSEDED
    }
}
