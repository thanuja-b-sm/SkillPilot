package com.skillpilot.dto.guidance;

import com.skillpilot.entity.guidance.CareerWorkValueProfile;
import com.skillpilot.entity.guidance.GuidanceEnums;
import com.skillpilot.entity.guidance.Phase4ScoringConfiguration;
import com.skillpilot.service.guidance.CareerReadinessEngine;
import com.skillpilot.service.guidance.CareerSuitabilityEngine;
import com.skillpilot.service.guidance.Phase4GuidanceEvaluationService;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Explicit validated DTOs for Phase 4 /api/v2/guidance/** and /api/admin/guidance/**.
 *
 * CRITICAL SAFEGUARD: There is NO combinedScore, overallScore, or blended ranking field anywhere in these DTOs.
 */
public final class Phase4Dtos {
    private Phase4Dtos() {}

    public record CareerReferenceVersionsDto(
            String careerRiasecProfileId,
            String careerRiasecSourceScale,
            String okbPublicationId,
            String careerWorkValuesVersion,
            String academicAliasVersion,
            String careerRequirementsSnapshotSha256,
            String inputSnapshotSha256,
            boolean snapshotChecksumValid
    ) {}

    public record Phase3SnapshotMetaDto(
            String interestProfileId,
            String interestVersionCode
    ) {}

    public record GuidanceEvaluationDto(
            String evaluationId,
            String careerId,
            String careerTitle,
            String category,
            boolean isCurrent,
            LocalDateTime evaluatedAt,
            String configVersion,
            String suitabilityVersion,
            String readinessVersion,
            Phase3SnapshotMetaDto phase3Snapshot,
            CareerReferenceVersionsDto careerReferenceVersions,
            CareerSuitabilityEngine.SuitabilityResult suitability,
            CareerReadinessEngine.ReadinessResult readiness
    ) {
        public static GuidanceEvaluationDto from(Phase4GuidanceEvaluationService.EvaluationView v) {
            var e = v.entity();
            return new GuidanceEvaluationDto(
                    e.getId(),
                    e.getCareer().getId(),
                    v.careerTitle(),
                    v.careerCategory(),
                    Boolean.TRUE.equals(e.getIsCurrent()),
                    e.getCreatedAt(),
                    e.getConfigVersion(),
                    e.getSuitabilityVersion(),
                    e.getReadinessVersion(),
                    new Phase3SnapshotMetaDto(
                            e.getInterestProfile() != null ? e.getInterestProfile().getId() : null,
                            e.getInterestProfile() != null ? e.getInterestProfile().getVersion().getVersionCode() : null
                    ),
                    new CareerReferenceVersionsDto(
                            e.getCareerRiasecProfile() != null ? e.getCareerRiasecProfile().getId() : null,
                            e.getCareerRiasecSourceScale(),
                            e.getOkbPublication() != null ? e.getOkbPublication().getId() : null,
                            e.getCareerWorkValuesVersion(),
                            e.getAcademicAliasVersion(),
                            e.getCareerRequirementsSnapshotSha256(),
                            e.getInputSnapshotSha256(),
                            v.snapshotChecksumValid()
                    ),
                    v.detail().suitability(),
                    v.detail().readiness()
            );
        }
    }

    public record TargetGapAnalysisDto(
            String careerId,
            String careerTitle,
            String category,
            String selectionSource,
            String sourceEvaluationId,
            LocalDateTime targetSelectedAt,
            boolean hasEvaluation,
            boolean isStale,
            String staleReason,
            String evaluationId,
            LocalDateTime evaluatedAt,
            String configVersion,
            String readinessVersion,
            BigDecimal readinessScore,
            BigDecimal conservativeFulfillmentScore,
            GuidanceEnums.ReadinessBand readinessBand,
            BigDecimal skillCoveragePct,
            CareerReadinessEngine.VerificationSummary verificationSummary,
            int totalRequiredSkillsCount,
            int essentialTotalCount,
            int essentialMetCount,
            int metSkillsCount,
            List<CareerReadinessEngine.SkillGapItem> essentialGaps,
            List<CareerReadinessEngine.SkillGapItem> supportingGaps,
            List<CareerReadinessEngine.SkillGapItem> unassessedSkills,
            List<CareerReadinessEngine.MetSkillItem> metSkills,
            boolean snapshotChecksumValid,
            String inputSnapshotSha256
    ) {}

    public record GuidanceConfigDto(
            String id,
            String configVersion,
            String suitabilityVersion,
            String readinessVersion,
            String academicAliasVersion,
            BigDecimal riasecWeight,
            BigDecimal workValuesWeight,
            BigDecimal academicWeight,
            BigDecimal riasecWeightFloor,
            BigDecimal elevationWarningSpreadThreshold,
            BigDecimal essentialSkillMultiplier,
            GuidanceEnums.ConfigStatus status,
            boolean isActive,
            String publishedBy,
            LocalDateTime publishedAt,
            String rationale
    ) {
        public static GuidanceConfigDto from(Phase4ScoringConfiguration c) {
            return new GuidanceConfigDto(
                    c.getId(), c.getConfigVersion(), c.getSuitabilityVersion(),
                    c.getReadinessVersion(), c.getAcademicAliasVersion(),
                    c.getRiasecWeight(), c.getWorkValuesWeight(), c.getAcademicWeight(),
                    c.getRiasecWeightFloor(), c.getElevationWarningSpreadThreshold(),
                    c.getEssentialSkillMultiplier(), c.getStatus(), Boolean.TRUE.equals(c.getIsActive()),
                    c.getPublishedBy(), c.getPublishedAt(), c.getRationale()
            );
        }
    }

    public record PublishConfigRequest(
            @NotBlank @Size(max = 64) String configVersion,
            @NotNull @DecimalMin("0.000") @DecimalMax("1.000") BigDecimal riasecWeight,
            @NotNull @DecimalMin("0.000") @DecimalMax("1.000") BigDecimal workValuesWeight,
            @NotNull @DecimalMin("0.000") @DecimalMax("1.000") BigDecimal academicWeight,
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal riasecWeightFloor,
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal elevationWarningSpreadThreshold,
            @NotNull @DecimalMin("1.00") @DecimalMax("5.00") BigDecimal essentialSkillMultiplier,
            @NotBlank @Size(max = 2000) String rationale
    ) {}

    public record UpsertWorkValuesRequest(
            @NotNull @NotEmpty Map<String, BigDecimal> values,
            GuidanceEnums.WorkValueReviewStatus reviewStatus,
            @Size(max = 500) String sourceNote
    ) {}

    public record GuidanceRuntimeSummaryDto(
            String activeConfigVersion,
            String suitabilityVersion,
            String readinessVersion,
            String academicAliasVersion,
            long activeCareerCount,
            long approvedRiasecCareerCount,
            long approvedWorkValueRowCount,
            long totalWorkValueRowCount,
            BigDecimal roadmapCapacityBufferRatio,
            BigDecimal roadmapMinCapacityBufferRatio,
            BigDecimal roadmapMaxCapacityBufferRatio
    ) {}

    public record WorkValueProfileDto(
            String id,
            String careerId,
            String valueCode,
            BigDecimal targetScore,
            GuidanceEnums.WorkValueReviewStatus reviewStatus,
            String sourceNote,
            LocalDateTime updatedAt
    ) {
        public static WorkValueProfileDto from(CareerWorkValueProfile w) {
            return new WorkValueProfileDto(
                    w.getId(), w.getCareer().getId(), w.getValueCode(),
                    w.getTargetScore(), w.getReviewStatus(), w.getSourceNote(), w.getUpdatedAt()
            );
        }
    }
}
