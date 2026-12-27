package com.skillpilot.entity.okb;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "okb_dataset_releases", uniqueConstraints = {
    @UniqueConstraint(name = "uq_okb_release_identity", columnNames = {"provider", "version", "sha256_checksum"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OkbDatasetRelease {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, length = 32)
    private String provider;

    @Column(nullable = false, length = 64)
    private String version;

    @Column(name = "sha256_checksum", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String sha256Checksum;

    @Column(name = "source_uri", length = 500)
    private String sourceUri;

    @Column(name = "release_date")
    private LocalDate releaseDate;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "import_status", nullable = false, length = 32)
    @Builder.Default
    private OkbEnums.ReleaseImportStatus importStatus = OkbEnums.ReleaseImportStatus.PENDING;

    @Column(name = "record_count")
    private Integer recordCount;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "imported_by", length = 64)
    private String importedBy;

    @Column(name = "imported_at")
    private LocalDateTime importedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
