package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "market_observations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketObservation {

    @Id
    @Column(length = 36)
    private String id;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "career_id", nullable = false)
    private Career career;

    @Transient
    public String getCareerId() {
        return career != null ? career.getId() : null;
    }

    @Transient
    public String getCareerTitle() {
        return career != null ? career.getTitle() : null;
    }


    @Column(nullable = false, length = 32)

    private String source; // BLS, DCS, ILOSTAT, ADZUNA, ONET, LICENSED_FEED, CSV_IMPORT

    @Column(name = "source_external_id", length = 100)
    private String sourceExternalId;

    @Column(name = "source_version", length = 50)
    private String sourceVersion;

    @Column(name = "metric_type", nullable = false, length = 50)
    private String metricType;

    @Column(name = "numeric_value")
    private Double numericValue;

    @Column(name = "text_value", columnDefinition = "TEXT")
    private String textValue;

    @Column(length = 50)
    private String unit;

    @Column(length = 10)
    private String currency;

    @Column(nullable = false, length = 50)
    @Builder.Default
    private String geography = "GLOBAL"; // LK, US, EU, GLOBAL

    @Column(name = "period_start")
    private LocalDate periodStart;

    @Column(name = "period_end")
    private LocalDate periodEnd;

    @Column(name = "sample_size")
    private Long sampleSize;

    @Column(length = 50)
    private String coverage;

    @Column(length = 150)
    private String methodology;

    @Column(nullable = false, length = 32)
    @Builder.Default
    private String confidence = "INSUFFICIENT_DATA"; // HIGH, MEDIUM, LOW, INSUFFICIENT_DATA

    @Column(name = "is_projection", nullable = false)
    @Builder.Default
    private Boolean isProjection = false;

    @Column(name = "data_classification", nullable = false, length = 40)
    @Builder.Default
    private String dataClassification = "UNVERIFIED"; // OFFICIAL_RELEASE, DEVELOPMENT_FIXTURE, UNVERIFIED

    @Column(name = "is_synthetic_fixture", nullable = false)
    @Builder.Default
    private Boolean isSyntheticFixture = false;

    @Column(name = "retrieved_at", nullable = false)
    @Builder.Default
    private LocalDateTime retrievedAt = LocalDateTime.now();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
