package com.skillpilot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.repository.DatabaseBackupRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class DatabaseBackupServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final DatabaseBackupService service = new DatabaseBackupService(
            mock(DatabaseBackupRepository.class),
            mock(DataSource.class),
            mock(AdminAuditService.class),
            objectMapper
    );

    @TempDir
    Path tempDir;

    @Test
    void extractsValidArchiveAndVerifiesSqlChecksum() throws Exception {
        String sql = "CREATE TABLE sample (id INT PRIMARY KEY);\nINSERT INTO sample VALUES (1);\n";
        byte[] sqlBytes = sql.getBytes(StandardCharsets.UTF_8);
        String manifest = objectMapper.writeValueAsString(Map.of(
                "formatVersion", "skillpilot-mysql-zip-v1",
                "schemaVersion", "33",
                "sqlSha256", sha256(sqlBytes),
                "tableCounts", Map.of("sample", 1),
                "foreignKeyCount", 0
        ));
        Path archive = tempDir.resolve("valid.zip");
        writeZip(archive, Map.of("manifest.json", manifest.getBytes(StandardCharsets.UTF_8), "database.sql", sqlBytes));

        Path extracted = tempDir.resolve("extracted.sql");
        var parsed = service.extractAndValidateArchive(archive, extracted);
        assertEquals("33", parsed.path("schemaVersion").asText());
        assertEquals(sql, Files.readString(extracted, StandardCharsets.UTF_8));
    }

    @Test
    void rejectsPathTraversalAndDisallowedEntries() throws Exception {
        Path archive = tempDir.resolve("traversal.zip");
        writeZip(archive, Map.of("../evil.sh", "rm -rf /".getBytes(StandardCharsets.UTF_8), "manifest.json", "{}".getBytes(StandardCharsets.UTF_8)));

        Path extracted = tempDir.resolve("out1.sql");
        IOException error = assertThrows(IOException.class, () -> service.extractAndValidateArchive(archive, extracted));
        assertTrue(error.getMessage().contains("disallowed entry"));
    }

    @Test
    void rejectsCorruptedSqlChecksum() throws Exception {
        byte[] sqlBytes = "CREATE TABLE t (id INT);\n".getBytes(StandardCharsets.UTF_8);
        String manifest = objectMapper.writeValueAsString(Map.of(
                "formatVersion", "skillpilot-mysql-zip-v1",
                "schemaVersion", "33",
                "sqlSha256", "0".repeat(64),
                "tableCounts", Map.of("t", 0)
        ));
        Path archive = tempDir.resolve("bad_checksum.zip");
        writeZip(archive, Map.of("manifest.json", manifest.getBytes(StandardCharsets.UTF_8), "database.sql", sqlBytes));

        Path extracted = tempDir.resolve("out2.sql");
        IOException error = assertThrows(IOException.class, () -> service.extractAndValidateArchive(archive, extracted));
        assertTrue(error.getMessage().contains("checksum"));
    }

    @Test
    void rejectsUnsupportedBackupFormatVersion() throws Exception {
        byte[] sqlBytes = "CREATE TABLE t (id INT);\n".getBytes(StandardCharsets.UTF_8);
        String manifest = objectMapper.writeValueAsString(Map.of(
                "formatVersion", "legacy-sql-v0",
                "schemaVersion", "31",
                "sqlSha256", sha256(sqlBytes),
                "tableCounts", Map.of("t", 0)
        ));
        Path archive = tempDir.resolve("bad_version.zip");
        writeZip(archive, Map.of("manifest.json", manifest.getBytes(StandardCharsets.UTF_8), "database.sql", sqlBytes));

        Path extracted = tempDir.resolve("out3.sql");
        IOException error = assertThrows(IOException.class, () -> service.extractAndValidateArchive(archive, extracted));
        assertTrue(error.getMessage().contains("Unsupported backup format version"));
    }

    @Test
    void redactsSecretsWithoutStringIndexErrorsWhenShortened() {
        String longSecret = "s".repeat(1200);
        String sanitized = service.safeError(new RuntimeException("mysql failed --password=" + longSecret));
        assertFalse(sanitized.contains("sssss"));
        assertTrue(sanitized.contains("[redacted]"));
    }

    private static void writeZip(Path path, Map<String, byte[]> entries) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(path))) {
            for (var entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                zip.write(entry.getValue());
                zip.closeEntry();
            }
        }
    }

    private static String sha256(byte[] data) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }
}
