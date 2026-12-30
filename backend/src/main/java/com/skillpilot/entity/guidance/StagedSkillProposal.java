package com.skillpilot.entity.guidance;

import com.skillpilot.entity.SkillCategory;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "staged_skill_proposals")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StagedSkillProposal {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "proposed_skill_id", nullable = false, unique = true, length = 64)
    private String proposedSkillId;

    @Column(nullable = false, length = 100)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private SkillCategory category;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String definition;

    @Column(name = "related_skill_ids_json", columnDefinition = "TEXT")
    private String relatedSkillIdsJson;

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
