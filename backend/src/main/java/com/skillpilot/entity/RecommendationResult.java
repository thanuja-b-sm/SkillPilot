package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "recommendation_results")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationResult {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "run_id", nullable = false)
    private RecommendationRun run;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "career_id", nullable = false)
    private Career career;

    @Column(name = "career_title", length = 100, nullable = false)
    private String careerTitle;

    @Column(name = "rank_position", nullable = false)
    private Integer rankPosition;

    @Column(name = "fit_score", nullable = false)
    private Integer fitScore;

    @Column(name = "fit_label", length = 50, nullable = false)
    private String fitLabel;

    @Column(name = "confidence", length = 50, nullable = false)
    private String confidence;

    @Column(name = "confidence_label", length = 50, nullable = false)
    private String confidenceLabel;

    @Column(name = "recommendation_level", length = 50, nullable = false)
    private String recommendationLevel;

    @Column(name = "dimension_scores", columnDefinition = "TEXT")
    private String dimensionScores;

    @Column(name = "dimension_explanations", columnDefinition = "TEXT")
    private String dimensionExplanations;

    @Column(name = "confidence_reasons", columnDefinition = "TEXT")
    private String confidenceReasons;

    @Column(name = "key_strengths", columnDefinition = "TEXT")
    private String keyStrengths;

    @Column(name = "key_gaps", columnDefinition = "TEXT")
    private String keyGaps;

    @Column(name = "fit_reason", columnDefinition = "TEXT", nullable = false)
    private String fitReason;

    @Column(name = "evidence_coverage", nullable = false)
    private Double evidenceCoverage;

    @Column(name = "skill_coverage", nullable = false)
    private Double skillCoverage;

    @Column(name = "assessed_skills_count", nullable = false)
    private Integer assessedSkillsCount;

    @Column(name = "total_required_skills_count", nullable = false)
    private Integer totalRequiredSkillsCount;

    @Column(name = "is_excluded", nullable = false)
    @Builder.Default
    private Boolean isExcluded = false;

    @Column(name = "user_preference", length = 50)
    private String userPreference;

    @Column(name = "algorithm_version", length = 50, nullable = false)
    private String algorithmVersion;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
