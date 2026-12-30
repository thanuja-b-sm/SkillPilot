package com.skillpilot.entity;

import com.skillpilot.entity.guidance.Phase4GuidanceEvaluation;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "roadmaps", indexes = {
    @Index(name = "idx_roadmaps_user_status", columnList = "user_id, status"),
    @Index(name = "idx_roadmaps_career", columnList = "target_career_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Roadmap {

    @Id
    @Column(length = 36)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "target_career_id", nullable = false)
    private Career career;

    @Column(name = "duration_months", nullable = false)
    private Integer durationMonths;

    @Column(name = "duration_weeks", nullable = false)
    private Integer durationWeeks;

    @Column(name = "weekly_hours", nullable = false)
    private Integer weeklyHours;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.DECIMAL)
    @Column(name = "weekly_capacity_hours", nullable = false)
    @Builder.Default
    private Double weeklyCapacityHours = 6.8;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.DECIMAL)
    @Column(name = "planning_budget_hours", nullable = false)
    @Builder.Default
    private Double planningBudgetHours = 163.2;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.DECIMAL)
    @Column(name = "planned_hours", nullable = false)
    private Double plannedHours;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "expected_end_date", nullable = false)
    private LocalDate expectedEndDate;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private RoadmapStatus status = RoadmapStatus.ACTIVE;

    @Column(name = "algorithm_version", nullable = false, length = 50)
    @Builder.Default
    private String algorithmVersion = "Adaptive Roadmap v5.0";

    @Column(name = "source_gap_snapshot", columnDefinition = "TEXT")
    private String sourceGapSnapshot;

    @Column(name = "gap_fingerprint", length = 128)
    private String gapFingerprint;

    @Column(name = "adaptive_status", nullable = false, length = 30)
    @Builder.Default
    private String adaptiveStatus = "ON_TRACK";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_evaluation_id")
    private Phase4GuidanceEvaluation sourceEvaluation;

    @Column(name = "source_snapshot_sha256", length = 64, columnDefinition = "CHAR(64)")
    private String sourceSnapshotSha256;

    @Column(name = "source_config_version", length = 64)
    private String sourceConfigVersion;

    @Column(name = "capacity_buffer_ratio", nullable = false, precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal capacityBufferRatio = new BigDecimal("0.85");

    @Column(name = "version_number", nullable = false)
    @Builder.Default
    private Integer versionNumber = 1;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supersedes_roadmap_id")
    private Roadmap supersedesRoadmap;

    @Column(name = "starting_level", length = 24)
    private String startingLevel;

    @Column(name = "desired_level", length = 24)
    private String desiredLevel;

    @Column(name = "personal_instructions", columnDefinition = "TEXT")
    private String personalInstructions;

    @Column(name = "structured_preferences_json", columnDefinition = "TEXT")
    private String structuredPreferencesJson;

    @Column(name = "feasibility_status", length = 24)
    private String feasibilityStatus;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.DECIMAL)
    @Column(name = "estimated_required_hours", precision = 6, scale = 1)
    private BigDecimal estimatedRequiredHours;

    @Column(name = "planning_rationale", columnDefinition = "TEXT")
    private String planningRationale;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "roadmap", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("phaseOrder ASC")
    @Builder.Default
    private List<RoadmapPhase> phases = new ArrayList<>();

    @OneToMany(mappedBy = "roadmap", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("createdAt DESC")
    @Builder.Default
    private List<RoadmapActivity> activities = new ArrayList<>();
}
