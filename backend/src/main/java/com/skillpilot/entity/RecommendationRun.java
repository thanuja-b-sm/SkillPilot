package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "recommendation_runs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationRun {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "algorithm_version", length = 50, nullable = false)
    private String algorithmVersion;

    @Column(name = "dataset_version", length = 50, nullable = false)
    private String datasetVersion;

    @Column(name = "config_snapshot", columnDefinition = "LONGTEXT", nullable = false)
    private String configSnapshot;

    @Column(name = "evidence_snapshot", columnDefinition = "LONGTEXT", nullable = false)
    private String evidenceSnapshot;

    @Column(name = "requirements_snapshot", columnDefinition = "LONGTEXT", nullable = false)
    private String requirementsSnapshot;

    @Column(name = "input_fingerprint", length = 64, nullable = false)
    private String inputFingerprint;

    @Column(name = "run_trigger", length = 50, nullable = false)
    private String trigger; // DISCOVERY_COMPLETED, EVIDENCE_UPDATED, MANUAL_RECALCULATION, INITIAL_EVALUATION

    @Column(name = "status", length = 20, nullable = false)
    private String status; // CURRENT, SUPERSEDED, FAILED

    @Column(name = "result_count", nullable = false)
    @Builder.Default
    private Integer resultCount = 0;

    @Column(name = "top_career_id", length = 100)
    private String topCareerId;

    @Column(name = "top_career_title", length = 100)
    private String topCareerTitle;

    @Column(name = "top_fit_score")
    private Integer topFitScore;

    @Column(name = "top_confidence", length = 50)
    private String topConfidence;

    @Column(name = "change_type", length = 50)
    private String changeType; // INITIAL_RUN, USER_EVIDENCE_CHANGED, CAREER_DATA_CHANGED, ALGORITHM_CHANGED, MANUAL_RECALCULATION, NO_CHANGE

    @Column(name = "changed_dimensions", columnDefinition = "TEXT")
    private String changedDimensions; // JSON list e.g. ["SKILLS", "INTERESTS"]

    @Column(name = "generated_at", nullable = false)
    private LocalDateTime generatedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "run", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<RecommendationResult> results = new ArrayList<>();
}
