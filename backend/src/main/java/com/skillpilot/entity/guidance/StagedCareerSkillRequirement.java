package com.skillpilot.entity.guidance;

import com.skillpilot.entity.StagedCareerRecord;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "staged_career_skill_requirements")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StagedCareerSkillRequirement {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "career_id", nullable = false, length = 64)
    private String careerId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "staged_career_record_id")
    private StagedCareerRecord stagedCareerRecord;

    @Column(name = "skill_id", nullable = false, length = 64)
    private String skillId;

    @Column(name = "is_new_skill_proposal", nullable = false)
    @Builder.Default
    private Boolean isNewSkillProposal = false;

    @Column(name = "proposed_required_level", nullable = false)
    private Integer proposedRequiredLevel;

    @Column(name = "proposed_is_essential", nullable = false)
    @Builder.Default
    private Boolean proposedIsEssential = false;

    @Column(name = "source_provider", nullable = false, length = 32)
    @Builder.Default
    private String sourceProvider = "ONET";

    @Column(name = "source_version", nullable = false, length = 32)
    @Builder.Default
    private String sourceVersion = "31.1";

    @Column(name = "evidence_json", columnDefinition = "TEXT")
    private String evidenceJson;

    @Column(columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "review_status", nullable = false, length = 20)
    @Builder.Default
    private String reviewStatus = "PENDING_REVIEW";

    @Column(name = "review_note", columnDefinition = "TEXT")
    private String reviewNote;

    @Column(name = "reviewed_by", length = 100)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
