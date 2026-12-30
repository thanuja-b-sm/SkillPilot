package com.skillpilot.entity.guidance;

import com.skillpilot.entity.Career;
import com.skillpilot.entity.User;
import com.skillpilot.entity.assessment.StudentInterestProfile;
import com.skillpilot.entity.okb.CareerRiasecProfile;
import com.skillpilot.entity.okb.OkbCareerPublication;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "phase4_guidance_evaluations", uniqueConstraints = {
        @UniqueConstraint(name = "uq_p4_eval_active", columnNames = {"active_current_key"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Phase4GuidanceEvaluation {

    @Id
    @Column(length = 64)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "career_id", nullable = false)
    private Career career;

    @Column(name = "config_version", nullable = false, length = 64)
    private String configVersion;

    @Column(name = "suitability_version", nullable = false, length = 64)
    private String suitabilityVersion;

    @Column(name = "readiness_version", nullable = false, length = 64)
    private String readinessVersion;

    @Column(name = "academic_alias_version", nullable = false, length = 64)
    private String academicAliasVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interest_profile_id")
    private StudentInterestProfile interestProfile;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "career_riasec_profile_id")
    private CareerRiasecProfile careerRiasecProfile;

    @Column(name = "career_riasec_source_scale", length = 32)
    private String careerRiasecSourceScale;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "okb_publication_id")
    private OkbCareerPublication okbPublication;

    @Column(name = "career_work_values_version", length = 64)
    private String careerWorkValuesVersion;

    @Column(name = "career_requirements_snapshot_sha256", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String careerRequirementsSnapshotSha256;

    @Column(name = "input_snapshot_json", nullable = false, columnDefinition = "LONGTEXT")
    private String inputSnapshotJson;

    @Column(name = "input_snapshot_sha256", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String inputSnapshotSha256;

    @Column(name = "suitability_score", precision = 5, scale = 2)
    private BigDecimal suitabilityScore;

    @Column(name = "suitability_coverage_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal suitabilityCoveragePct;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "suitability_confidence", nullable = false, length = 32)
    private GuidanceEnums.SuitabilityConfidence suitabilityConfidence;

    @Column(name = "readiness_score", precision = 5, scale = 2)
    private BigDecimal readinessScore;

    @Column(name = "conservative_fulfillment_score", precision = 5, scale = 2)
    private BigDecimal conservativeFulfillmentScore;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "readiness_band", nullable = false, length = 32)
    private GuidanceEnums.ReadinessBand readinessBand;

    @Column(name = "skill_coverage_pct", precision = 5, scale = 2)
    private BigDecimal skillCoveragePct;

    @Column(name = "verification_rate_pct", precision = 5, scale = 2)
    private BigDecimal verificationRatePct;

    @Column(name = "any_verified_rate_pct", precision = 5, scale = 2)
    private BigDecimal anyVerifiedRatePct;

    @Column(name = "detail_json", nullable = false, columnDefinition = "LONGTEXT")
    private String detailJson;

    @Column(name = "is_current", nullable = false)
    @Builder.Default
    private Boolean isCurrent = true;

    @Column(name = "active_current_key", length = 130, insertable = false, updatable = false)
    private String activeCurrentKey;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
