package com.skillpilot.entity.okb;

import com.skillpilot.entity.Career;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "okb_career_publications", uniqueConstraints = {
    @UniqueConstraint(name = "uq_okb_cpub_career_rev", columnNames = {"career_id", "revision_number"}),
    @UniqueConstraint(name = "uq_okb_cpub_active_published", columnNames = {"active_published_career"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OkbCareerPublication {

    @Id
    @Column(length = 64)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "career_id", nullable = false)
    private Career career;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "riasec_profile_id")
    private CareerRiasecProfile riasecProfile;

    @Column(name = "revision_number", nullable = false)
    private Integer revisionNumber;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "publication_status", nullable = false, length = 24)
    @Builder.Default
    private OkbEnums.PublicationStatus publicationStatus = OkbEnums.PublicationStatus.DRAFT;

    @Column(name = "is_current_published", nullable = false)
    @Builder.Default
    private Boolean isCurrentPublished = false;

    @Column(columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "actor_id", length = 64)
    private String actorId;

    @Column(name = "snapshot_json", columnDefinition = "LONGTEXT")
    private String snapshotJson;

    @Column(name = "snapshot_sha256", length = 64, columnDefinition = "CHAR(64)")
    private String snapshotSha256;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "withdrawn_at")
    private LocalDateTime withdrawnAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "superseded_by_id")
    private OkbCareerPublication supersededBy;

    @Column(name = "active_published_career", length = 64, insertable = false, updatable = false)
    private String activePublishedCareer;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
