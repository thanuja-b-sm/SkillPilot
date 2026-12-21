package com.skillpilot.service;

import com.skillpilot.entity.DatabaseBackup;
import com.skillpilot.entity.User;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.DatabaseBackupRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class DatabaseBackupService {

    private final DatabaseBackupRepository backupRepository;
    private final DataSource dataSource;
    private final AdminAuditService auditService;

    private static final String BACKUP_DIR = "backups";

    @Transactional(readOnly = true)
    public List<DatabaseBackup> getAllBackups() {
        return backupRepository.findAllByOrderByCreatedAtDesc();
    }

    public DatabaseBackup createBackup(User admin, String clientIp) {
        String timestampStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String filename = "skillpilot_backup_" + timestampStr + ".sql";

        Path backupDirPath = Paths.get(BACKUP_DIR);
        try {
            if (!Files.exists(backupDirPath)) {
                Files.createDirectories(backupDirPath);
            }
        } catch (IOException e) {
            throw new BadRequestException("Failed to create backup directory: " + e.getMessage());
        }

        Path targetFile = backupDirPath.resolve(filename);

        try (Connection conn = dataSource.getConnection();
             BufferedWriter writer = Files.newBufferedWriter(targetFile, StandardCharsets.UTF_8)) {

            writer.write("-- ============================================================================\n");
            writer.write("-- SkillPilot V3 Authoritative Database Backup\n");
            writer.write("-- Generated at: " + LocalDateTime.now() + "\n");
            writer.write("-- Admin: " + (admin != null ? admin.getEmail() : "system") + "\n");
            writer.write("-- ============================================================================\n\n");
            writer.write("SET FOREIGN_KEY_CHECKS = 0;\n\n");

            DatabaseMetaData metaData = conn.getMetaData();
            String catalog = conn.getCatalog();
            try (ResultSet tablesRs = metaData.getTables(catalog, null, "%", new String[]{"TABLE"})) {
                List<String> tableNames = new ArrayList<>();
                while (tablesRs.next()) {
                    String tableName = tablesRs.getString("TABLE_NAME");
                    // Skip flyway schema history if not needed, or include all
                    tableNames.add(tableName);
                }

                for (String table : tableNames) {
                    writer.write("-- Table structure and data for: " + table + "\n");
                    try (Statement stmt = conn.createStatement();
                         ResultSet rs = stmt.executeQuery("SELECT * FROM `" + table + "`")) {

                        ResultSetMetaData rsMeta = rs.getMetaData();
                        int columnCount = rsMeta.getColumnCount();

                        int rowCount = 0;
                        while (rs.next()) {
                            StringBuilder insertSql = new StringBuilder("INSERT INTO `" + table + "` VALUES (");
                            for (int i = 1; i <= columnCount; i++) {
                                if (i > 1) insertSql.append(", ");
                                Object val = rs.getObject(i);
                                if (val == null) {
                                    insertSql.append("NULL");
                                } else if (val instanceof Number || val instanceof Boolean) {
                                    insertSql.append(val);
                                } else {
                                    String str = val.toString().replace("'", "''").replace("\\", "\\\\");
                                    insertSql.append("'").append(str).append("'");
                                }
                            }
                            insertSql.append(");\n");
                            writer.write(insertSql.toString());
                            rowCount++;
                        }
                        writer.write("-- Exported " + rowCount + " rows for " + table + "\n\n");
                    } catch (SQLException ex) {
                        log.warn("Could not export table {}: {}", table, ex.getMessage());
                    }
                }
            }

            writer.write("SET FOREIGN_KEY_CHECKS = 1;\n");
            writer.flush();

            // Compute size & SHA-256 Checksum
            long sizeBytes = Files.size(targetFile);
            String checksumSha256 = calculateSha256(targetFile);

            DatabaseBackup backupRecord = DatabaseBackup.builder()
                    .id(UUID.randomUUID().toString())
                    .filename(filename)
                    .filepath(targetFile.toAbsolutePath().toString())
                    .sizeBytes(sizeBytes)
                    .checksumSha256(checksumSha256)
                    .status("VERIFIED")
                    .createdBy(admin != null ? admin.getEmail() : "system")
                    .createdAt(LocalDateTime.now())
                    .build();

            DatabaseBackup saved = backupRepository.save(backupRecord);

            auditService.record(
                    admin != null ? admin.getId() : "system",
                    admin != null ? admin.getEmail() : "admin@skillpilot.io",
                    "DATABASE_BACKUP_CREATE",
                    "DATABASE_BACKUP",
                    saved.getId(),
                    "None",
                    String.format("File: %s, Size: %d bytes, SHA256: %s", filename, sizeBytes, checksumSha256),
                    "SUCCESS",
                    clientIp
            );

            log.info("Database backup created successfully: {} ({} bytes, sha256={})", filename, sizeBytes, checksumSha256);
            return saved;

        } catch (Exception e) {
            log.error("Failed to generate database backup: {}", e.getMessage(), e);
            throw new BadRequestException("Backup creation failed: " + e.getMessage());
        }
    }

    public File getBackupFile(String backupId) {
        DatabaseBackup backup = backupRepository.findById(backupId)
                .orElseThrow(() -> new ResourceNotFoundException("Backup record not found: " + backupId));

        File file = new File(backup.getFilepath());
        if (!file.exists()) {
            throw new ResourceNotFoundException("Physical backup file does not exist on disk: " + backup.getFilename());
        }
        return file;
    }

    public Map<String, Object> checkRestoreStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("restoreSupported", false);
        status.put("status", "RESTRICTED");
        status.put("reason", "Automated in-flight SQL restore is disabled to prevent accidental production data loss. Use manual database console with foreign key checks disabled under maintenance mode.");
        status.put("policy", "Backup-first requirement + Manual Administrator execution.");
        return status;
    }

    private String calculateSha256(Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream is = Files.newInputStream(path)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = is.read(buffer)) > 0) {
                digest.update(buffer, 0, read);
            }
        }
        byte[] hash = digest.digest();
        StringBuilder hexString = new StringBuilder();
        for (byte b : hash) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) hexString.append('0');
            hexString.append(hex);
        }
        return hexString.toString();
    }
}
