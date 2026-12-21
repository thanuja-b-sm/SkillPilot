package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StagedCareerResponse {

    private String id;
    private String ingestionRunId;
    private String source;
    private String sourceExternalId;
    private String sourceTitle;
    private String proposedCareerId;
    private String proposedTitle;
    private String proposedCategory;
    private String proposedDescription;
    private String changeType; // NEW, UPDATED, UNCHANGED, RETIRED, CONFLICT
    private String reviewStatus; // PENDING_REVIEW, APPROVED, REJECTED, MERGED, DEFERRED
    private String mappingStatus; // EXACT_MATCH, HIGH_CONFIDENCE, LOW_CONFIDENCE, UNMAPPED
    private String confidence;
    private String stagedSkillsJson;
    private String stagedAliasesJson;
    private String diffSummaryJson;
    private String validationIssues;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
}
