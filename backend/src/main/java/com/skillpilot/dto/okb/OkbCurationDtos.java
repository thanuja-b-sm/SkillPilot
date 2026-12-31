package com.skillpilot.dto.okb;

import com.skillpilot.entity.okb.*;
import com.skillpilot.service.okb.OkbPublishedKnowledgeQueryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Explicit validated request/response DTOs for Stage F OKB curation and publication APIs.
 * SECURITY: No request DTO accepts actorId, reviewerId, or publishedBy from clients.
 * Every mutating endpoint derives the actor exclusively from @AuthenticationPrincipal SecurityUser.
 */
public final class OkbCurationDtos {

    private OkbCurationDtos() {}

    // ------------------------------------------------------------------
    // Requests
    // ------------------------------------------------------------------

    public record GenerateCandidatesRequest(
            @NotBlank(message = "careerId is required")
            String careerId,
            @NotBlank(message = "releaseId is required")
            String releaseId,
            boolean includeExtendedScope,
            @Min(value = 1, message = "maxResults must be >= 1")
            @Max(value = 100, message = "maxResults must be <= 100")
            Integer maxResults
    ) {}

    public record CreateOccupationMappingRequest(
            @NotBlank(message = "careerId is required")
            String careerId,
            String sourceOccId,
            @NotBlank(message = "provider is required")
            @Size(max = 32, message = "provider must be <= 32 characters")
            String provider,
            @NotBlank(message = "externalId is required")
            @Size(max = 255, message = "externalId must be <= 255 characters")
            String externalId,
            @Size(max = 64, message = "sourceVersion must be <= 64 characters")
            String sourceVersion,
            @NotNull(message = "mappingType is required")
            OkbEnums.MappingType mappingType,
            @NotNull(message = "confidence is required")
            OkbEnums.MappingConfidence confidence,
            @NotBlank(message = "rationale is required")
            @Size(max = 4000, message = "rationale must be <= 4000 characters")
            String rationale
    ) {}

    public record CreateSkillMappingRequest(
            @NotBlank(message = "skillId is required")
            String skillId,
            String sourceConceptId,
            @NotBlank(message = "provider is required")
            @Size(max = 32, message = "provider must be <= 32 characters")
            String provider,
            @NotBlank(message = "externalId is required")
            @Size(max = 255, message = "externalId must be <= 255 characters")
            String externalId,
            @Size(max = 64, message = "sourceVersion must be <= 64 characters")
            String sourceVersion,
            @NotNull(message = "mappingType is required")
            OkbEnums.MappingType mappingType,
            @NotNull(message = "confidence is required")
            OkbEnums.MappingConfidence confidence,
            @NotBlank(message = "rationale is required")
            @Size(max = 4000, message = "rationale must be <= 4000 characters")
            String rationale
    ) {}

    public record ApproveMappingRequest(
            @NotBlank(message = "rationale is required")
            @Size(max = 4000, message = "rationale must be <= 4000 characters")
            String rationale,
            @NotNull(message = "mappingType is required")
            OkbEnums.MappingType mappingType,
            @NotNull(message = "confidence is required")
            OkbEnums.MappingConfidence confidence
    ) {}

    public record RationaleRequest(
            @NotBlank(message = "rationale is required")
            @Size(max = 4000, message = "rationale must be <= 4000 characters")
            String rationale
    ) {}

    public record ReviseOccupationMappingRequest(
            String sourceOccId,
            @Size(max = 64, message = "sourceVersion must be <= 64 characters")
            String sourceVersion,
            OkbEnums.MappingType mappingType,
            OkbEnums.MappingConfidence confidence,
            @NotBlank(message = "rationale is required")
            @Size(max = 4000, message = "rationale must be <= 4000 characters")
            String rationale
    ) {}

    public record ReviseSkillMappingRequest(
            String sourceConceptId,
            @Size(max = 64, message = "sourceVersion must be <= 64 characters")
            String sourceVersion,
            OkbEnums.MappingType mappingType,
            OkbEnums.MappingConfidence confidence,
            @NotBlank(message = "rationale is required")
            @Size(max = 4000, message = "rationale must be <= 4000 characters")
            String rationale
    ) {}

    public record CreateDirectRiasecRequest(
            @NotBlank(message = "sourceRiasecProfileId is required")
            String sourceRiasecProfileId,
            @NotNull(message = "derivationMethod is required")
            OkbEnums.RiasecDerivationMethod derivationMethod,
            @NotBlank(message = "rationale is required")
            @Size(max = 4000, message = "rationale must be <= 4000 characters")
            String rationale
    ) {}

    public record WeightedSourceRefRequest(
            @NotBlank(message = "sourceRiasecProfileId is required")
            String sourceRiasecProfileId,
            @NotNull(message = "weight is required")
            @DecimalMin(value = "0.0", inclusive = false, message = "weight must be > 0")
            @DecimalMax(value = "1.0", inclusive = true, message = "weight must be <= 1.0")
            BigDecimal weight
    ) {}

    public record CreateCompositeRiasecRequest(
            @NotEmpty(message = "weightedSources must contain at least 2 entries")
            @Size(min = 2, message = "weightedSources must contain at least 2 entries")
            List<@Valid WeightedSourceRefRequest> weightedSources,
            @NotBlank(message = "rationale is required")
            @Size(max = 4000, message = "rationale must be <= 4000 characters")
            String rationale
    ) {}

    // ------------------------------------------------------------------
    // Responses
    // ------------------------------------------------------------------

    public record OccupationMappingDto(
            String id,
            String mappingKey,
            Integer revisionNumber,
            Boolean isCurrent,
            String careerId,
            String sourceOccId,
            String provider,
            String externalId,
            String sourceVersion,
            OkbEnums.MappingType mappingType,
            OkbEnums.MappingConfidence confidence,
            OkbEnums.ReviewStatus reviewStatus,
            String rationale,
            String legacyMappingId,
            String reviewedBy,
            LocalDateTime reviewedAt,
            String supersededById,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public static OccupationMappingDto from(OkbOccupationMapping m) {
            return new OccupationMappingDto(
                    m.getId(),
                    m.getMappingKey(),
                    m.getRevisionNumber(),
                    m.getIsCurrent(),
                    m.getCareer().getId(),
                    m.getSourceOccupation() != null ? m.getSourceOccupation().getId() : null,
                    m.getProvider(),
                    m.getExternalId(),
                    m.getSourceVersion(),
                    m.getMappingType(),
                    m.getConfidence(),
                    m.getReviewStatus(),
                    m.getRationale(),
                    m.getLegacyMappingId(),
                    m.getReviewedBy(),
                    m.getReviewedAt(),
                    m.getSupersededBy() != null ? m.getSupersededBy().getId() : null,
                    m.getCreatedAt(),
                    m.getUpdatedAt()
            );
        }
    }

    public record SkillMappingDto(
            String id,
            String mappingKey,
            Integer revisionNumber,
            Boolean isCurrent,
            String skillId,
            String sourceConceptId,
            String provider,
            String externalId,
            String sourceVersion,
            OkbEnums.MappingType mappingType,
            OkbEnums.MappingConfidence confidence,
            OkbEnums.ReviewStatus reviewStatus,
            String rationale,
            String reviewedBy,
            LocalDateTime reviewedAt,
            String supersededById,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public static SkillMappingDto from(OkbSkillMapping m) {
            return new SkillMappingDto(
                    m.getId(),
                    m.getMappingKey(),
                    m.getRevisionNumber(),
                    m.getIsCurrent(),
                    m.getSkill().getId(),
                    m.getSourceConcept() != null ? m.getSourceConcept().getId() : null,
                    m.getProvider(),
                    m.getExternalId(),
                    m.getSourceVersion(),
                    m.getMappingType(),
                    m.getConfidence(),
                    m.getReviewStatus(),
                    m.getRationale(),
                    m.getReviewedBy(),
                    m.getReviewedAt(),
                    m.getSupersededBy() != null ? m.getSupersededBy().getId() : null,
                    m.getCreatedAt(),
                    m.getUpdatedAt()
            );
        }
    }

    public record CareerRiasecProfileDto(
            String id,
            String careerId,
            Integer revisionNumber,
            Boolean isCurrent,
            BigDecimal rScore,
            BigDecimal iScore,
            BigDecimal aScore,
            BigDecimal sScore,
            BigDecimal eScore,
            BigDecimal cScore,
            OkbEnums.RiasecDerivationMethod derivationMethod,
            String sourceRiasecRefsJson,
            String curatorRationale,
            OkbEnums.ReviewStatus reviewStatus,
            String approvedBy,
            LocalDateTime approvedAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public static CareerRiasecProfileDto from(CareerRiasecProfile p) {
            return new CareerRiasecProfileDto(
                    p.getId(),
                    p.getCareer().getId(),
                    p.getRevisionNumber(),
                    p.getIsCurrent(),
                    p.getRScore(),
                    p.getIScore(),
                    p.getAScore(),
                    p.getSScore(),
                    p.getEScore(),
                    p.getCScore(),
                    p.getDerivationMethod(),
                    p.getSourceRiasecRefsJson(),
                    p.getCuratorRationale(),
                    p.getReviewStatus(),
                    p.getApprovedBy(),
                    p.getApprovedAt(),
                    p.getCreatedAt(),
                    p.getUpdatedAt()
            );
        }
    }

    public record CareerPublicationDto(
            String id,
            String careerId,
            String riasecProfileId,
            Integer revisionNumber,
            OkbEnums.PublicationStatus publicationStatus,
            Boolean isCurrentPublished,
            String rationale,
            String actorId,
            String snapshotJson,
            String snapshotSha256,
            LocalDateTime publishedAt,
            LocalDateTime withdrawnAt,
            String supersededById,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public static CareerPublicationDto from(OkbCareerPublication p) {
            return new CareerPublicationDto(
                    p.getId(),
                    p.getCareer().getId(),
                    p.getRiasecProfile() != null ? p.getRiasecProfile().getId() : null,
                    p.getRevisionNumber(),
                    p.getPublicationStatus(),
                    p.getIsCurrentPublished(),
                    p.getRationale(),
                    p.getActorId(),
                    p.getSnapshotJson(),
                    p.getSnapshotSha256(),
                    p.getPublishedAt(),
                    p.getWithdrawnAt(),
                    p.getSupersededBy() != null ? p.getSupersededBy().getId() : null,
                    p.getCreatedAt(),
                    p.getUpdatedAt()
            );
        }
    }

    public record PublishedCareerSnapshotDto(
            CareerPublicationDto publication,
            CareerRiasecProfileDto riasecProfile,
            List<OccupationMappingDto> approvedMappings
    ) {
        public static PublishedCareerSnapshotDto from(OkbPublishedKnowledgeQueryService.PublishedCareerSnapshot s) {
            return new PublishedCareerSnapshotDto(
                    CareerPublicationDto.from(s.publication()),
                    s.riasecProfile() != null ? CareerRiasecProfileDto.from(s.riasecProfile()) : null,
                    s.approvedMappings().stream().map(OccupationMappingDto::from).toList()
            );
        }
    }
}
