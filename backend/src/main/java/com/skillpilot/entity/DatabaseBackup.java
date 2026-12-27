package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "database_backups", indexes = {
    @Index(name = "idx_db_backups_created", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DatabaseBackup {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 255)
    private String filename;

    @Column(nullable = false, length = 500)
    private String filepath;

    @Column(name = "size_bytes", nullable = false)
    private Long sizeBytes;

    @Column(name = "checksum_sha256", nullable = false, length = 64)
    private String checksumSha256;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String status = "QUEUED";

    @Column(name = "format_version", length = 50)
    private String formatVersion;

    @Column(name = "application_version", length = 50)
    private String applicationVersion;

    @Column(name = "schema_version", length = 20)
    private String schemaVersion;

    @Column(name = "manifest_json", columnDefinition = "LONGTEXT")
    private String manifestJson;

    @Column(name = "restore_verified_at")
    private LocalDateTime restoreVerifiedAt;

    @Column(name = "verification_database", length = 64)
    private String verificationDatabase;

    @Column(name = "verification_error", length = 1000)
    private String verificationError;

    @Column(name = "created_by", nullable = false, length = 150)
    private String createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
