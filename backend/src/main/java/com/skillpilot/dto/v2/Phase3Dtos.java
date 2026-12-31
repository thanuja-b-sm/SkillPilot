package com.skillpilot.dto.v2;

import com.skillpilot.entity.assessment.*;
import com.skillpilot.service.assessment.AdaptiveBranchingEngine;
import com.skillpilot.service.assessment.ProgressiveAssessmentService;
import com.skillpilot.service.assessment.StudentEvidenceService;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Explicit validated request/response DTOs for Phase 3 /api/v2/* and /api/admin/* endpoints.
 * SECURITY: No student request DTO accepts userId, actorId, verificationStatus, verifiedBy, or verifiedAt.
 */
public final class Phase3Dtos {

    public static final String EXPLORATORY_NOTICE =
            "Scores are exploratory interest signals, not probabilities of career success or measures of ability.";

    private Phase3Dtos() {}

    // --- Requests ---
    public record StartSessionRequest(
            @NotNull(message = "level is required")
            AssessmentEnums.AssessmentLevel level,
            String parentSessionId,
            @Size(max = 64, message = "idempotencyKey must be <= 64 characters")
            String idempotencyKey
    ) {}

    public record SaveResponseRequest(
            @NotBlank(message = "optionId is required")
            String optionId
    ) {}

    public record CreateOrUpdateEvidenceRequest(
            @NotBlank(message = "skillId is required")
            String skillId,
            @Min(value = 0, message = "proficiencyLevel must be >= 0 or null")
            @Max(value = 5, message = "proficiencyLevel must be <= 5 or null")
            Integer proficiencyLevel,
            @NotNull(message = "evidenceSource is required")
            AssessmentEnums.SkillEvidenceSource evidenceSource,
            @NotBlank(message = "title is required")
            @Size(max = 200, message = "title must be <= 200 characters")
            String title,
            @Size(max = 4000, message = "description must be <= 4000 characters")
            String description,
            @Size(max = 500, message = "artifactUrl must be <= 500 characters")
            String artifactUrl,
            @Size(max = 150, message = "issuer must be <= 150 characters")
            String issuer,
            LocalDate evidenceDate
    ) {}

    public record VerifyEvidenceRequest(
            @NotNull(message = "verificationStatus is required")
            AssessmentEnums.VerificationStatus verificationStatus,
            @NotBlank(message = "rationale is required")
            @Size(max = 2000, message = "rationale must be <= 2000 characters")
            String rationale
    ) {}

    // --- Responses ---
    public record VersionStatusDto(
            String id,
            String versionCode,
            String title,
            AssessmentEnums.InstrumentStatus status,
            boolean isExploratory,
            String disclaimerText,
            boolean hasConsented,
            LocalDateTime consentAt,
            LocalDateTime publishedAt
    ) {}

    public record AdminVersionSummaryDto(
            String id,
            String versionCode,
            String title,
            AssessmentEnums.InstrumentStatus status,
            boolean isExploratory,
            long itemCount,
            LocalDateTime publishedAt
    ) {}

    public record AdminAssessmentOverviewDto(
            String publishedVersionId,
            String publishedVersionCode,
            String publishedVersionTitle,
            long versionCount,
            long activeItemCount,
            long level1ItemCount,
            long level2ItemCount,
            long riasecItemCount,
            long workValueItemCount,
            long activeRuleCount,
            long totalSessions,
            long completedSessions,
            long inProgressSessions,
            long abandonedSessions,
            long currentInterestProfileCount
    ) {}

    public record AdminAssessmentItemDto(
            String id,
            String itemCode,
            AssessmentEnums.AssessmentLevel level,
            AssessmentEnums.ConstructDomain constructDomain,
            String dimensionCode,
            String promptText,
            AssessmentEnums.ResponseFormat responseFormat,
            int displayOrder,
            boolean isActive
    ) {}

    public record AdminAdaptiveRuleDto(
            String id,
            String ruleCode,
            int priority,
            AssessmentEnums.TriggerType triggerType,
            String description,
            String conditionJson,
            boolean isActive
    ) {}

    public record AdminVersionDetailDto(
            String id,
            String versionCode,
            String title,
            AssessmentEnums.InstrumentStatus status,
            boolean isExploratory,
            String disclaimerText,
            LocalDateTime publishedAt,
            List<AdminAssessmentItemDto> items,
            List<AdminAdaptiveRuleDto> adaptiveRules
    ) {}

    public record OptionDto(String optionId, String optionCode, String label, int numericValue) {
        public static OptionDto from(PgAssessmentOption o) {
            return new OptionDto(o.getId(), o.getOptionCode(), o.getLabel(), o.getNumericValue());
        }
    }

    public record ItemDto(
            String itemId,
            String itemCode,
            AssessmentEnums.AssessmentLevel level,
            AssessmentEnums.ConstructDomain constructDomain,
            String dimensionCode,
            String promptText,
            AssessmentEnums.ResponseFormat responseFormat,
            List<OptionDto> options
    ) {}

    public record SessionSummaryDto(
            String sessionId,
            String versionCode,
            AssessmentEnums.AssessmentLevel level,
            String parentSessionId,
            AssessmentEnums.SessionStatus status,
            int answeredCount,
            int totalAssignedCount,
            LocalDateTime startedAt,
            LocalDateTime lastActivityAt,
            LocalDateTime completedAt
    ) {
        public static SessionSummaryDto from(PgAssessmentSession s) {
            return new SessionSummaryDto(
                    s.getId(),
                    s.getVersion().getVersionCode(),
                    s.getLevel(),
                    s.getParentSession() != null ? s.getParentSession().getId() : null,
                    s.getStatus(),
                    s.getAnsweredCount(),
                    s.getTotalAssignedCount(),
                    s.getStartedAt(),
                    s.getLastActivityAt(),
                    s.getCompletedAt()
            );
        }
    }

    public record SessionDetailDto(
            String sessionId,
            String versionCode,
            AssessmentEnums.AssessmentLevel level,
            String parentSessionId,
            AssessmentEnums.SessionStatus status,
            boolean isExploratory,
            String disclaimerText,
            int answeredCount,
            int totalAssignedCount,
            boolean resumedOrIdempotent,
            List<String> triggeredRuleCodes,
            List<ItemDto> items,
            Map<String, String> responses
    ) {}

    public record ResponseSavedDto(
            String responseId,
            String sessionId,
            String itemId,
            String optionId,
            int numericValue,
            int answeredCount,
            int totalAssignedCount,
            LocalDateTime updatedAt
    ) {}

    public record Level2RecommendationDto(
            boolean recommended,
            int suggestedItemCount,
            List<String> reasons
    ) {
        public static Level2RecommendationDto from(AdaptiveBranchingEngine.BranchingResult r) {
            if (r == null) return new Level2RecommendationDto(false, 0, List.of());
            return new Level2RecommendationDto(r.recommended(), r.assignedItemCodes().size(), r.studentFriendlyReasons());
        }
    }

    public record InterestProfileDto(
            String profileId,
            String sessionId,
            String versionCode,
            boolean isExploratory,
            boolean isCurrent,
            Map<String, BigDecimal> riasecScores,
            Map<String, ProgressiveAssessmentService.DimensionCoverage> dimensionCoverage,
            Map<String, BigDecimal> workValues,
            BigDecimal overallCoveragePct,
            Level2RecommendationDto level2Recommendation,
            String notice,
            LocalDateTime createdAt
    ) {}

    public record CompleteSessionResponseDto(
            SessionSummaryDto session,
            InterestProfileDto profile
    ) {}

    public record EvidenceAuditDto(
            String id,
            AssessmentEnums.EvidenceAuditAction actionType,
            String actorId,
            String previousStatus,
            String newStatus,
            String rationale,
            LocalDateTime createdAt
    ) {
        public static EvidenceAuditDto from(StudentSkillEvidenceAudit a) {
            return new EvidenceAuditDto(
                    a.getId(), a.getActionType(), a.getActorId(),
                    a.getPreviousStatus(), a.getNewStatus(), a.getRationale(), a.getCreatedAt());
        }
    }

    public record EvidenceDto(
            String id,
            String skillId,
            String skillName,
            Integer proficiencyLevel,
            AssessmentEnums.SkillEvidenceSource evidenceSource,
            AssessmentEnums.VerificationStatus verificationStatus,
            String title,
            String description,
            String artifactUrl,
            String issuer,
            LocalDate evidenceDate,
            String verifiedBy,
            LocalDateTime verifiedAt,
            String verificationRationale,
            boolean isArchived,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            List<EvidenceAuditDto> auditHistory
    ) {
        public static EvidenceDto from(StudentSkillEvidence e, List<StudentSkillEvidenceAudit> audits) {
            return new EvidenceDto(
                    e.getId(),
                    e.getSkill().getId(),
                    e.getSkill().getName(),
                    e.getProficiencyLevel(),
                    e.getEvidenceSource(),
                    e.getVerificationStatus(),
                    e.getTitle(),
                    e.getDescription(),
                    e.getArtifactUrl(),
                    e.getIssuer(),
                    e.getEvidenceDate(),
                    e.getVerifiedBy(),
                    e.getVerifiedAt(),
                    e.getVerificationRationale(),
                    Boolean.TRUE.equals(e.getIsArchived()),
                    e.getCreatedAt(),
                    e.getUpdatedAt(),
                    audits != null ? audits.stream().map(EvidenceAuditDto::from).toList() : List.of()
            );
        }
    }

    public record AdminEvidenceDto(
            String id,
            String studentId,
            String studentName,
            String studentEmail,
            String skillId,
            String skillName,
            Integer proficiencyLevel,
            AssessmentEnums.SkillEvidenceSource evidenceSource,
            AssessmentEnums.VerificationStatus verificationStatus,
            String title,
            String description,
            String artifactUrl,
            String issuer,
            LocalDate evidenceDate,
            String verifiedBy,
            LocalDateTime verifiedAt,
            String verificationRationale,
            LocalDateTime updatedAt
    ) {
        public static AdminEvidenceDto from(StudentSkillEvidence e) {
            return new AdminEvidenceDto(
                    e.getId(),
                    e.getUser().getId(),
                    e.getUser().getName(),
                    e.getUser().getEmail(),
                    e.getSkill().getId(),
                    e.getSkill().getName(),
                    e.getProficiencyLevel(),
                    e.getEvidenceSource(),
                    e.getVerificationStatus(),
                    e.getTitle(),
                    e.getDescription(),
                    e.getArtifactUrl(),
                    e.getIssuer(),
                    e.getEvidenceDate(),
                    e.getVerifiedBy(),
                    e.getVerifiedAt(),
                    e.getVerificationRationale(),
                    e.getUpdatedAt()
            );
        }
    }

    public record EvidenceSummaryResponseDto(List<StudentEvidenceService.EvidenceSummaryItem> items) {}

    public record ConsentResponseDto(boolean hasConsented, LocalDateTime consentAt) {}
}
