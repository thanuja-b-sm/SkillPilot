package com.skillpilot.entity.okb;

import com.skillpilot.entity.Skill;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "okb_skill_mappings", uniqueConstraints = {
    @UniqueConstraint(name = "uq_okb_smap_key_rev", columnNames = {"mapping_key", "revision_number"}),
    @UniqueConstraint(name = "uq_okb_smap_active_approved", columnNames = {"active_approved_key"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OkbSkillMapping {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "mapping_key", nullable = false, length = 128)
    private String mappingKey;

    @Column(name = "revision_number", nullable = false)
    private Integer revisionNumber;

    @Column(name = "is_current", nullable = false)
    @Builder.Default
    private Boolean isCurrent = true;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_concept_id")
    private OkbSourceConcept sourceConcept;

    @Column(nullable = false, length = 32)
    private String provider;

    @Column(name = "external_id", nullable = false, length = 255)
    private String externalId;

    @Column(name = "source_version", length = 64)
    private String sourceVersion;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "mapping_type", nullable = false, length = 32)
    @Builder.Default
    private OkbEnums.MappingType mappingType = OkbEnums.MappingType.DIRECT;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(nullable = false, length = 24)
    @Builder.Default
    private OkbEnums.MappingConfidence confidence = OkbEnums.MappingConfidence.MEDIUM;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "review_status", nullable = false, length = 32)
    @Builder.Default
    private OkbEnums.ReviewStatus reviewStatus = OkbEnums.ReviewStatus.PENDING_REVIEW;

    @Column(columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "reviewed_by", length = 64)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "superseded_by_id")
    private OkbSkillMapping supersededBy;

    @Column(name = "active_approved_key", length = 128, insertable = false, updatable = false)
    private String activeApprovedKey;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
