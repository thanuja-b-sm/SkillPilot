package com.skillpilot.dto.okb;

import com.skillpilot.entity.okb.*;
import com.skillpilot.service.okb.OkbCandidateGenerationService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Explicit read-only response DTOs for Stage F OKB Admin APIs.
 * Raw JPA entities are never exposed over HTTP.
 */
public final class OkbReadDtos {

    private OkbReadDtos() {}

    public record DatasetReleaseDto(
            String id,
            String provider,
            String version,
            String sha256Checksum,
            String sourceUri,
            LocalDate releaseDate,
            OkbEnums.ReleaseImportStatus importStatus,
            Integer recordCount,
            String errorMessage,
            String importedBy,
            LocalDateTime importedAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public static DatasetReleaseDto from(OkbDatasetRelease r) {
            return new DatasetReleaseDto(
                    r.getId(),
                    r.getProvider(),
                    r.getVersion(),
                    r.getSha256Checksum(),
                    r.getSourceUri(),
                    r.getReleaseDate(),
                    r.getImportStatus(),
                    r.getRecordCount(),
                    r.getErrorMessage(),
                    r.getImportedBy(),
                    r.getImportedAt(),
                    r.getCreatedAt(),
                    r.getUpdatedAt()
            );
        }
    }

    public record RawSourceRecordDto(
            String id,
            String releaseId,
            String sourceFile,
            Integer sourceRowNumber,
            String entityKind,
            String externalId,
            String payloadSha256,
            String rawPayloadJson,
            OkbEnums.RawResolutionStatus resolutionStatus,
            String canonicalEntityId,
            String quarantineReason,
            LocalDateTime createdAt
    ) {
        public static RawSourceRecordDto from(OkbRawSourceRecord r) {
            return new RawSourceRecordDto(
                    r.getId(),
                    r.getRelease().getId(),
                    r.getSourceFile(),
                    r.getSourceRowNumber(),
                    r.getEntityKind(),
                    r.getExternalId(),
                    r.getPayloadSha256(),
                    r.getRawPayloadJson(),
                    r.getResolutionStatus(),
                    r.getCanonicalEntityId(),
                    r.getQuarantineReason(),
                    r.getCreatedAt()
            );
        }
    }

    public record SourceOccupationDto(
            String id,
            String releaseId,
            String provider,
            String version,
            String externalId,
            String canonicalRawId,
            String preferredLabel,
            String altLabelsJson,
            String description,
            String classificationCode,
            String classificationScheme,
            String sourceStatus,
            Integer jobZone,
            String sourceModifiedAt,
            String sourceAttributesJson,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public static SourceOccupationDto from(OkbSourceOccupation o) {
            return new SourceOccupationDto(
                    o.getId(),
                    o.getRelease().getId(),
                    o.getRelease().getProvider(),
                    o.getRelease().getVersion(),
                    o.getExternalId(),
                    o.getCanonicalRawRecord().getId(),
                    o.getPreferredLabel(),
                    o.getAltLabelsJson(),
                    o.getDescription(),
                    o.getClassificationCode(),
                    o.getClassificationScheme(),
                    o.getSourceStatus(),
                    o.getJobZone(),
                    o.getSourceModifiedAt(),
                    o.getSourceAttributesJson(),
                    o.getCreatedAt(),
                    o.getUpdatedAt()
            );
        }
    }

    public record SourceConceptDto(
            String id,
            String releaseId,
            String provider,
            String version,
            String externalId,
            String canonicalRawId,
            String preferredLabel,
            String altLabelsJson,
            String description,
            OkbEnums.ConceptKind conceptKind,
            String sourceConceptType,
            String reuseLevel,
            String sourceStatus,
            Boolean isDigitalSkill,
            String sourceModifiedAt,
            String sourceAttributesJson,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public static SourceConceptDto from(OkbSourceConcept c) {
            return new SourceConceptDto(
                    c.getId(),
                    c.getRelease().getId(),
                    c.getRelease().getProvider(),
                    c.getRelease().getVersion(),
                    c.getExternalId(),
                    c.getCanonicalRawRecord().getId(),
                    c.getPreferredLabel(),
                    c.getAltLabelsJson(),
                    c.getDescription(),
                    c.getConceptKind(),
                    c.getSourceConceptType(),
                    c.getReuseLevel(),
                    c.getSourceStatus(),
                    c.getIsDigitalSkill(),
                    c.getSourceModifiedAt(),
                    c.getSourceAttributesJson(),
                    c.getCreatedAt(),
                    c.getUpdatedAt()
            );
        }
    }

    public record SourceOccConceptRelDto(
            String id,
            String releaseId,
            String sourceOccupationId,
            String sourceConceptId,
            String conceptExternalId,
            String conceptPreferredLabel,
            OkbEnums.ConceptKind conceptKind,
            OkbEnums.OccConceptRelationType relationType,
            BigDecimal onetImportance,
            BigDecimal onetLevel,
            String sourceAttributesJson,
            LocalDateTime createdAt
    ) {
        public static SourceOccConceptRelDto from(OkbSourceOccConceptRel r) {
            OkbSourceConcept c = r.getSourceConcept();
            return new SourceOccConceptRelDto(
                    r.getId(),
                    r.getRelease().getId(),
                    r.getSourceOccupation().getId(),
                    c.getId(),
                    c.getExternalId(),
                    c.getPreferredLabel(),
                    c.getConceptKind(),
                    r.getRelationType(),
                    r.getOnetImportance(),
                    r.getOnetLevel(),
                    r.getSourceAttributesJson(),
                    r.getCreatedAt()
            );
        }
    }

    public record SourceRiasecProfileDto(
            String id,
            String releaseId,
            String sourceOccupationId,
            BigDecimal rScore,
            BigDecimal iScore,
            BigDecimal aScore,
            BigDecimal sScore,
            BigDecimal eScore,
            BigDecimal cScore,
            String scaleName,
            String dateUpdated,
            String sourceRawId,
            LocalDateTime createdAt
    ) {
        public static SourceRiasecProfileDto from(OkbSourceRiasecProfile p) {
            return new SourceRiasecProfileDto(
                    p.getId(),
                    p.getRelease().getId(),
                    p.getSourceOccupation().getId(),
                    p.getRScore(),
                    p.getIScore(),
                    p.getAScore(),
                    p.getSScore(),
                    p.getEScore(),
                    p.getCScore(),
                    p.getScaleName(),
                    p.getDateUpdated(),
                    p.getSourceRawRecord() != null ? p.getSourceRawRecord().getId() : null,
                    p.getCreatedAt()
            );
        }
    }

    public record AuditEventDto(
            String id,
            String entityType,
            String entityId,
            String actionType,
            String actorId,
            String previousState,
            String newState,
            String rationale,
            String metadataJson,
            LocalDateTime createdAt
    ) {
        public static AuditEventDto from(OkbCurationAuditEvent e) {
            return new AuditEventDto(
                    e.getId(),
                    e.getEntityType(),
                    e.getEntityId(),
                    e.getActionType(),
                    e.getActorId(),
                    e.getPreviousState(),
                    e.getNewState(),
                    e.getRationale(),
                    e.getMetadataJson(),
                    e.getCreatedAt()
            );
        }
    }

    public record CandidateEvidenceDto(
            String canonicalMappingKey,
            String careerId,
            String careerTitle,
            String sourceOccId,
            String provider,
            String externalId,
            String preferredLabel,
            String classificationCode,
            OkbCandidateGenerationService.ScopeTier scopeTier,
            boolean exactNormalizedLabelMatch,
            double tokenOverlapScore,
            double descriptionOverlapScore,
            double uncalibratedRankingSignal,
            Set<String> matchedTokens,
            List<String> inclusionReasons,
            List<String> ambiguityNotes
    ) {
        public static CandidateEvidenceDto from(OkbCandidateGenerationService.CandidateEvidence c) {
            return new CandidateEvidenceDto(
                    c.getCanonicalMappingKey(),
                    c.getCareerId(),
                    c.getCareerTitle(),
                    c.getSourceOccId(),
                    c.getProvider(),
                    c.getExternalId(),
                    c.getPreferredLabel(),
                    c.getClassificationCode(),
                    c.getScopeTier(),
                    c.isExactNormalizedLabelMatch(),
                    c.getTokenOverlapScore(),
                    c.getDescriptionOverlapScore(),
                    c.getUncalibratedRankingSignal(),
                    c.getMatchedTokens(),
                    c.getInclusionReasons(),
                    c.getAmbiguityNotes()
            );
        }
    }
}
