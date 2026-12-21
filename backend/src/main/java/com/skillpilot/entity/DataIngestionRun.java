package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "data_ingestion_runs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DataIngestionRun {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 32)
    private String source; // ONET, ESCO, BLS, ILOSTAT, DCS, ADZUNA, CSV_IMPORT

    @Column(name = "source_version", length = 50)
    private String sourceVersion;

    @Column(name = "trigger_type", nullable = false, length = 32)
    @Builder.Default
    private String triggerType = "MANUAL"; // MANUAL, SCHEDULED, CSV_UPLOAD

    @CreationTimestamp
    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String status = "IN_PROGRESS"; // IN_PROGRESS, COMPLETED, FAILED, CANCELLED

    @Column(name = "record_count", nullable = false)
    @Builder.Default
    private Integer recordCount = 0;

    @Column(name = "new_count", nullable = false)
    @Builder.Default
    private Integer newCount = 0;

    @Column(name = "updated_count", nullable = false)
    @Builder.Default
    private Integer updatedCount = 0;

    @Column(name = "unchanged_count", nullable = false)
    @Builder.Default
    private Integer unchangedCount = 0;

    @Column(name = "rejected_count", nullable = false)
    @Builder.Default
    private Integer rejectedCount = 0;

    @Column(name = "review_count", nullable = false)
    @Builder.Default
    private Integer reviewCount = 0;

    @Column(name = "published_count", nullable = false)
    @Builder.Default
    private Integer publishedCount = 0;

    @Column(name = "error_count", nullable = false)
    @Builder.Default
    private Integer errorCount = 0;

    @Column(length = 64)
    private String checksum;

    @Column(name = "error_log", columnDefinition = "TEXT")
    private String errorLog;

    @Column(name = "created_by", nullable = false, length = 100)
    @Builder.Default
    private String createdBy = "system";
}
