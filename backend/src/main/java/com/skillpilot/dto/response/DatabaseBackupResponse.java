package com.skillpilot.dto.response;

import com.skillpilot.entity.DatabaseBackup;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

@Value
@Builder
public class DatabaseBackupResponse {
    String id;
    String filename;
    Long sizeBytes;
    String checksumSha256;
    String status;
    String formatVersion;
    String applicationVersion;
    String schemaVersion;
    LocalDateTime createdAt;
    LocalDateTime restoreVerifiedAt;
    String verificationError;

    public static DatabaseBackupResponse from(DatabaseBackup backup) {
        return DatabaseBackupResponse.builder()
                .id(backup.getId())
                .filename(backup.getFilename())
                .sizeBytes(backup.getSizeBytes())
                .checksumSha256(backup.getChecksumSha256())
                .status(backup.getStatus())
                .formatVersion(backup.getFormatVersion())
                .applicationVersion(backup.getApplicationVersion())
                .schemaVersion(backup.getSchemaVersion())
                .createdAt(backup.getCreatedAt())
                .restoreVerifiedAt(backup.getRestoreVerifiedAt())
                .verificationError(backup.getVerificationError())
                .build();
    }
}
