package com.skillpilot.entity.okb;

import com.skillpilot.entity.Career;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "career_riasec_profiles", uniqueConstraints = {
    @UniqueConstraint(name = "uq_crp_career_rev", columnNames = {"career_id", "revision_number"}),
    @UniqueConstraint(name = "uq_crp_active_approved", columnNames = {"active_approved_career"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerRiasecProfile {

    @Id
    @Column(length = 64)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "career_id", nullable = false)
    private Career career;

    @Column(name = "revision_number", nullable = false)
    private Integer revisionNumber;

    @Column(name = "is_current", nullable = false)
    @Builder.Default
    private Boolean isCurrent = true;

    @Column(name = "r_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal rScore;

    @Column(name = "i_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal iScore;

    @Column(name = "a_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal aScore;

    @Column(name = "s_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal sScore;

    @Column(name = "e_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal eScore;

    @Column(name = "c_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal cScore;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "derivation_method", nullable = false, length = 32)
    private OkbEnums.RiasecDerivationMethod derivationMethod;

    @Column(name = "source_riasec_refs_json", columnDefinition = "LONGTEXT")
    private String sourceRiasecRefsJson;

    @Column(name = "curator_rationale", columnDefinition = "TEXT")
    private String curatorRationale;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "review_status", nullable = false, length = 32)
    @Builder.Default
    private OkbEnums.ReviewStatus reviewStatus = OkbEnums.ReviewStatus.PENDING_REVIEW;

    @Column(name = "approved_by", length = 64)
    private String approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "active_approved_career", length = 64, insertable = false, updatable = false)
    private String activeApprovedCareer;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
