package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "market_source_metadata")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketSourceMetadata {

    @Id
    @Column(length = 32)
    private String source; // ONET, ESCO, BLS, ILOSTAT, DCS, ADZUNA

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String status = "HEALTHY"; // HEALTHY, DEGRADED, NOT_CONFIGURED, FAILED

    @Column(name = "current_release", length = 50)
    private String currentRelease;

    @Column(name = "license_type", nullable = false, length = 100)
    private String licenseType;

    @Column(name = "terms_url", nullable = false, length = 255)
    private String termsUrl;

    @Column(name = "attribution_text", columnDefinition = "TEXT", nullable = false)
    private String attributionText;

    @Column(name = "coverage_geographies", nullable = false, length = 200)
    private String coverageGeographies;

    @Column(name = "last_attempt_at")
    private LocalDateTime lastAttemptAt;

    @Column(name = "last_success_at")
    private LocalDateTime lastSuccessAt;

    @Column(name = "last_failure_at")
    private LocalDateTime lastFailureAt;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    @Column(name = "failure_count", nullable = false)
    @Builder.Default
    private Integer failureCount = 0;

    @Column(name = "next_scheduled_refresh")
    private LocalDateTime nextScheduledRefresh;

    @Column(name = "refresh_cadence", nullable = false, length = 50)
    @Builder.Default
    private String refreshCadence = "MONTHLY";

    @Column(name = "is_configured", nullable = false)
    @Builder.Default
    private Boolean isConfigured = true;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
