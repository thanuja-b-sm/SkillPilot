package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "matching_configurations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MatchingConfiguration {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, unique = true, length = 50)
    private String version;

    @Column(name = "algorithm_version", nullable = false, length = 50)
    @Builder.Default
    private String algorithmVersion = "Deterministic Algorithm v5.0";

    @Column(name = "skill_weight", nullable = false, precision = 5, scale = 3)
    @Builder.Default
    private BigDecimal skillWeight = new BigDecimal("0.350");

    @Column(name = "interest_weight", nullable = false, precision = 5, scale = 3)
    @Builder.Default
    private BigDecimal interestWeight = new BigDecimal("0.200");

    @Column(name = "orientation_weight", nullable = false, precision = 5, scale = 3)
    @Builder.Default
    private BigDecimal orientationWeight = new BigDecimal("0.150");

    @Column(name = "experience_weight", nullable = false, precision = 5, scale = 3)
    @Builder.Default
    private BigDecimal experienceWeight = new BigDecimal("0.150");

    @Column(name = "education_weight", nullable = false, precision = 5, scale = 3)
    @Builder.Default
    private BigDecimal educationWeight = new BigDecimal("0.150");

    @Column(name = "threshold_strong_fit", nullable = false)
    @Builder.Default
    private Integer thresholdStrongFit = 80;

    @Column(name = "threshold_good_fit", nullable = false)
    @Builder.Default
    private Integer thresholdGoodFit = 65;

    @Column(name = "threshold_possible_fit", nullable = false)
    @Builder.Default
    private Integer thresholdPossibleFit = 50;

    @Column(name = "min_evidence_threshold", nullable = false)
    @Builder.Default
    private Integer minEvidenceThreshold = 0;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String status = "ACTIVE"; // ACTIVE, SUPERSEDED

    @Column(name = "published_at", nullable = false)
    private LocalDateTime publishedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
