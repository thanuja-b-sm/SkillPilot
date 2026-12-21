package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "staged_career_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StagedCareerRecord {

    @Id
    @Column(length = 36)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ingestion_run_id", nullable = false)
    private DataIngestionRun ingestionRun;

    @Column(nullable = false, length = 32)
    private String source;

    @Column(name = "source_external_id", nullable = false, length = 100)
    private String sourceExternalId;

    @Column(name = "source_title", nullable = false, length = 150)
    private String sourceTitle;

    @Column(name = "proposed_career_id", length = 64)
    private String proposedCareerId;

    @Column(name = "proposed_title", nullable = false, length = 150)
    private String proposedTitle;

    @Column(name = "proposed_category", nullable = false, length = 100)
    private String proposedCategory;

    @Column(name = "proposed_description", columnDefinition = "TEXT", nullable = false)
    private String proposedDescription;

    @Column(name = "change_type", nullable = false, length = 20)
    @Builder.Default
    private String changeType = "NEW"; // NEW, UPDATED, UNCHANGED, RETIRED, CONFLICT

    @Column(name = "review_status", nullable = false, length = 20)
    @Builder.Default
    private String reviewStatus = "PENDING_REVIEW"; // PENDING_REVIEW, APPROVED, REJECTED, MERGED, DEFERRED

    @Column(name = "mapping_status", nullable = false, length = 20)
    @Builder.Default
    private String mappingStatus = "UNMAPPED"; // EXACT_MATCH, HIGH_CONFIDENCE, LOW_CONFIDENCE, UNMAPPED

    @Column(nullable = false, length = 16)
    @Builder.Default
    private String confidence = "MEDIUM"; // HIGH, MEDIUM, LOW

    @Column(name = "staged_skills_json", columnDefinition = "LONGTEXT")
    private String stagedSkillsJson;

    @Column(name = "staged_aliases_json", columnDefinition = "TEXT")
    private String stagedAliasesJson;

    @Column(name = "diff_summary_json", columnDefinition = "TEXT")
    private String diffSummaryJson;

    @Column(name = "validation_issues", columnDefinition = "TEXT")
    private String validationIssues;

    @Column(name = "reviewed_by", length = 100)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
