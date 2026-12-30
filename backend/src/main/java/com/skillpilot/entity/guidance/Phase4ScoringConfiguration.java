package com.skillpilot.entity.guidance;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "phase4_scoring_configurations", uniqueConstraints = {
        @UniqueConstraint(name = "uq_p4_cfg_version", columnNames = {"config_version"}),
        @UniqueConstraint(name = "uq_p4_cfg_single_active", columnNames = {"active_config_guard"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Phase4ScoringConfiguration {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "config_version", nullable = false, length = 64)
    private String configVersion;

    @Column(name = "suitability_version", nullable = false, length = 64)
    private String suitabilityVersion;

    @Column(name = "readiness_version", nullable = false, length = 64)
    private String readinessVersion;

    @Column(name = "academic_alias_version", nullable = false, length = 64)
    private String academicAliasVersion;

    @Column(name = "riasec_weight", nullable = false, precision = 5, scale = 3)
    private BigDecimal riasecWeight;

    @Column(name = "work_values_weight", nullable = false, precision = 5, scale = 3)
    private BigDecimal workValuesWeight;

    @Column(name = "academic_weight", nullable = false, precision = 5, scale = 3)
    private BigDecimal academicWeight;

    @Column(name = "riasec_weight_floor", nullable = false, precision = 5, scale = 2)
    private BigDecimal riasecWeightFloor;

    @Column(name = "elevation_warning_spread_threshold", nullable = false, precision = 5, scale = 2)
    private BigDecimal elevationWarningSpreadThreshold;

    @Column(name = "essential_skill_multiplier", nullable = false, precision = 4, scale = 2)
    private BigDecimal essentialSkillMultiplier;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(nullable = false, length = 24)
    @Builder.Default
    private GuidanceEnums.ConfigStatus status = GuidanceEnums.ConfigStatus.DRAFT;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = false;

    @Column(name = "published_by", length = 64)
    private String publishedBy;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "active_config_guard", length = 32, insertable = false, updatable = false)
    private String activeConfigGuard;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
