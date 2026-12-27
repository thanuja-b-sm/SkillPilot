package com.skillpilot.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariDataSource;
import com.skillpilot.dto.response.DatabaseBackupResponse;
import com.skillpilot.entity.DatabaseBackup;
import com.skillpilot.entity.User;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.DatabaseBackupRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

@Service
@RequiredArgsConstructor
@Slf4j
public class DatabaseBackupService {

    private static final String FORMAT_VERSION = "skillpilot-mysql-zip-v1";
    private static final long MAX_ARCHIVE_BYTES = 4L * 1024 * 1024 * 1024;
    private static final String RESTORE_SCHEMA_PATTERN = "^sp_restore_check_[a-f0-9]{32}$";
    private final ReentrantLock restoreLock = new ReentrantLock();

    private final DatabaseBackupRepository backupRepository;
    private final DataSource dataSource;
    private final AdminAuditService auditService;
    private final ObjectMapper objectMapper;

    @Value("${skillpilot.backup.directory:backups}")
    private String backupDirectory;
    @Value("${skillpilot.backup.mysqldump-path:mysqldump}")
    private String mysqldumpPath;
    @Value("${skillpilot.backup.mysql-path:mysql}")
    private String mysqlPath;
    @Value("${skillpilot.backup.process-timeout-seconds:1800}")
    private long processTimeoutSeconds;
    @Value("${spring.datasource.password:}")
    private String configuredPassword;

    @Transactional(readOnly = true)
    public List<DatabaseBackupResponse> getAllBackups() {
        return backupRepository.findAllByOrderByCreatedAtDesc().stream().map(DatabaseBackupResponse::from).toList();
    }

    public DatabaseBackupResponse createBackup(User admin, String clientIp) {
        String id = UUID.randomUUID().toString();
        Path directory = Path.of(backupDirectory).toAbsolutePath().normalize();
        String filename = "skillpilot_backup_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
                + "_" + id.substring(0, 8) + ".zip";
        Path archive = directory.resolve(filename);
        Path sqlFile = directory.resolve(id + ".sql.tmp");
        Path processOutput = directory.resolve(id + ".process.tmp");
        DatabaseBackup backup = DatabaseBackup.builder()
                .id(id).filename(filename).filepath(archive.toString()).sizeBytes(0L).checksumSha256("0".repeat(64))
                .status("RUNNING").createdBy(admin == null ? "system" : admin.getEmail()).formatVersion(FORMAT_VERSION)
                .applicationVersion(applicationVersion()).build();
        backupRepository.save(backup);
        try {
            Files.createDirectories(directory);
            DbTarget target = databaseTarget();
            Map<String, Object> tableCounts;
            String schemaVersion;
            int foreignKeyCount;
            try (Connection sourceConnection = dataSource.getConnection()) {
                tableCounts = readTableCounts(sourceConnection);
                schemaVersion = schemaVersion(sourceConnection);
                foreignKeyCount = countForeignKeys(sourceConnection, target.database());
            }
            runNative(dumpCommand(target), null, sqlFile, processOutput);
            if (!Files.isRegularFile(sqlFile) || Files.size(sqlFile) == 0) throw new IOException("Native MySQL export was empty.");
            String sqlChecksum = sha256(sqlFile);
            Map<String, Object> manifest = new LinkedHashMap<>();
            manifest.put("formatVersion", FORMAT_VERSION);
            manifest.put("applicationVersion", applicationVersion());
            manifest.put("schemaVersion", schemaVersion);
            manifest.put("sourceDatabase", target.database());
            manifest.put("createdAt", LocalDateTime.now().toString());
            manifest.put("sqlSha256", sqlChecksum);
            manifest.put("tableCounts", tableCounts);
            manifest.put("tableCount", tableCounts.size());
            manifest.put("foreignKeyCount", foreignKeyCount);
            byte[] manifestBytes = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(manifest);
            writeArchive(archive, sqlFile, manifestBytes);

            backup.setSizeBytes(Files.size(archive));
            backup.setChecksumSha256(sha256(archive));
            backup.setSchemaVersion(schemaVersion);
            backup.setManifestJson(new String(manifestBytes, StandardCharsets.UTF_8));
            backup.setStatus("COMPLETED");
            backupRepository.save(backup);
            auditService.record(admin == null ? "system" : admin.getId(), admin == null ? "system" : admin.getEmail(),
                    "DATABASE_BACKUP_CREATE", "DATABASE_BACKUP", id, "RUNNING",
                    "Native MySQL archive completed; restore verification is pending.", "SUCCESS", clientIp);
            return DatabaseBackupResponse.from(backup);
        } catch (Exception e) {
            backup.setStatus("FAILED");
            backup.setVerificationError(safeError(e));
            backupRepository.save(backup);
            log.error("Native database export failed for backup {}: {}", id, safeError(e));
            auditService.record(admin == null ? "system" : admin.getId(), admin == null ? "system" : admin.getEmail(),
                    "DATABASE_BACKUP_CREATE", "DATABASE_BACKUP", id, "RUNNING", "Native MySQL archive creation failed.", "FAILED", clientIp);
            throw new BadRequestException("Database backup failed. Check the admin operation record and server log.");
        } finally {
            removeOwnedTemp(sqlFile);
            removeOwnedTemp(processOutput);
        }
    }

    public DatabaseBackupResponse verifyRestore(String backupId, User admin, String clientIp) {
        if (!restoreLock.tryLock()) {
            throw new BadRequestException("Another isolated restore verification is currently running. Retry after it finishes.");
        }
        try {
            return executeVerifyRestore(backupId, admin, clientIp);
        } finally {
            restoreLock.unlock();
        }
    }

    private DatabaseBackupResponse executeVerifyRestore(String backupId, User admin, String clientIp) {
        DatabaseBackup backup = backupRepository.findById(backupId)
                .orElseThrow(() -> new ResourceNotFoundException("Backup record not found."));
        Path directory = Path.of(backupDirectory).toAbsolutePath().normalize();
        Path archive = Path.of(backup.getFilepath()).toAbsolutePath().normalize();
        if (!archive.startsWith(directory) || !Files.isRegularFile(archive)) {
            throw new BadRequestException("Backup file is outside the configured backup directory or is missing.");
        }
        Path sqlFile = directory.resolve(UUID.randomUUID() + ".restore.tmp");
        Path processOutput = directory.resolve(UUID.randomUUID() + ".restore-process.tmp");
        String targetDatabase = "sp_restore_check_" + UUID.randomUUID().toString().replace("-", "");
        if (!targetDatabase.matches(RESTORE_SCHEMA_PATTERN)) {
            throw new IllegalStateException("Generated isolated restore schema name failed safety validation.");
        }
        boolean targetCreated = false;
        try {
            if (Files.size(archive) > MAX_ARCHIVE_BYTES) throw new IOException("Backup archive exceeds the configured verification size limit.");
            if (!sha256(archive).equalsIgnoreCase(backup.getChecksumSha256())) throw new IOException("Backup archive checksum does not match its registry record.");
            JsonNode manifest = extractAndValidateArchive(archive, sqlFile);
            Map<String, Object> expectedCounts = readCountMap(manifest.path("tableCounts"));
            int expectedFkCount = manifest.has("foreignKeyCount") ? manifest.path("foreignKeyCount").asInt(-1) : -1;
            DbTarget source = databaseTarget();
            runNative(mysqlCommand(source, "CREATE DATABASE `" + targetDatabase + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci"), null, processOutput, processOutput);
            targetCreated = true;
            runNative(mysqlCommand(source.forDatabase(targetDatabase), null), sqlFile, processOutput, processOutput);
            verifyRestoredDatabase(source, targetDatabase, expectedCounts, manifest.path("schemaVersion").asText(), expectedFkCount);
            runNative(mysqlCommand(source, "DROP DATABASE `" + targetDatabase + "`"), null, processOutput, processOutput);
            targetCreated = false;

            backup.setStatus("RESTORE_VERIFIED");
            backup.setRestoreVerifiedAt(LocalDateTime.now());
            backup.setVerificationDatabase(null);
            backup.setVerificationError(null);
            backupRepository.save(backup);
            auditService.record(admin == null ? "system" : admin.getId(), admin == null ? "system" : admin.getEmail(),
                    "DATABASE_BACKUP_RESTORE_VERIFY", "DATABASE_BACKUP", backupId,
                    "COMPLETED", "Isolated native MySQL restore, schema/version, table counts, FK integrity, and connectivity passed.", "SUCCESS", clientIp);
            return DatabaseBackupResponse.from(backup);
        } catch (Exception e) {
            backup.setStatus("COMPLETED");
            backup.setVerificationDatabase(targetCreated ? targetDatabase : null);
            backup.setVerificationError(safeError(e));
            backupRepository.save(backup);
            log.error("Isolated restore verification failed for backup {}: {}", backupId, safeError(e));
            auditService.record(admin == null ? "system" : admin.getId(), admin == null ? "system" : admin.getEmail(),
                    "DATABASE_BACKUP_RESTORE_VERIFY", "DATABASE_BACKUP", backupId,
                    "COMPLETED", "Isolated restore verification failed; active database was not targeted.", "FAILED", clientIp);
            throw new BadRequestException("Restore verification failed. The active database was not targeted; inspect the operation record.");
        } finally {
            if (targetCreated) log.error("Isolated restore database {} was retained after a failed check for forensic review.", targetDatabase);
            removeOwnedTemp(sqlFile);
            removeOwnedTemp(processOutput);
        }
    }

    public File getBackupFile(String backupId) {
        DatabaseBackup backup = backupRepository.findById(backupId)
                .orElseThrow(() -> new ResourceNotFoundException("Backup record not found."));
        Path directory = Path.of(backupDirectory).toAbsolutePath().normalize();
        Path path = Path.of(backup.getFilepath()).toAbsolutePath().normalize();
        if (!path.startsWith(directory) || !Files.isRegularFile(path)) {
            throw new ResourceNotFoundException("Registered backup archive is not available.");
        }
        return path.toFile();
    }

    public Map<String, Object> checkRestoreStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("restoreSupported", true);
        status.put("mode", "ISOLATED_VERIFICATION_ONLY");
        status.put("status", "AVAILABLE_IF_MYSQL_CLIENTS_AND_DATABASE_CREATE_PRIVILEGE_EXIST");
        status.put("reason", "Verification restores to a new generated temporary schema, checks manifest counts and schema version, then removes that temporary schema. It never replaces the active database.");
        status.put("formatVersion", FORMAT_VERSION);
        return status;
    }

    private void verifyRestoredDatabase(DbTarget source, String database, Map<String, Object> expected,
                                        String expectedVersion, int expectedFkCount) throws Exception {
        try (Connection connection = DriverManager.getConnection(source.jdbcUrlFor(database), source.username(), source.password())) {
            Set<String> actualTables = tableNames(connection);
            if (actualTables.size() != expected.size()) throw new IOException("Restored table count differs from the backup manifest.");
            for (Map.Entry<String, Object> table : expected.entrySet()) {
                String name = table.getKey();
                if (!actualTables.contains(name.toLowerCase(Locale.ROOT))) throw new IOException("A manifest table is absent after restore.");
                long actual = countRows(connection, name);
                long recorded = Long.parseLong(String.valueOf(table.getValue()));
                if (actual != recorded) throw new IOException("Restored row count differs for table " + name + ".");
            }
            if (!expectedVersion.equals(schemaVersion(connection))) throw new IOException("Restored Flyway schema version differs from the manifest.");
            if (expectedFkCount >= 0 && countForeignKeys(connection, database) != expectedFkCount) {
                throw new IOException("Restored foreign-key constraint count differs from the backup manifest.");
            }
            verifyForeignKeyReferences(connection, database);
            // Basic application-level schema reachability check
            for (String coreTable : List.of("users", "careers", "skills", "flyway_schema_history")) {
                if (actualTables.contains(coreTable)) {
                    countRows(connection, coreTable);
                }
            }
        }
    }

    private int countForeignKeys(Connection connection, String database) throws SQLException {
        String sql = "SELECT COUNT(DISTINCT CONSTRAINT_NAME) FROM information_schema.KEY_COLUMN_USAGE "
                + "WHERE TABLE_SCHEMA = ? AND REFERENCED_TABLE_NAME IS NOT NULL";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, database);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private void verifyForeignKeyReferences(Connection connection, String database) throws SQLException, IOException {
        String sql = "SELECT TABLE_NAME, CONSTRAINT_NAME, COLUMN_NAME, REFERENCED_TABLE_NAME, REFERENCED_COLUMN_NAME "
                + "FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA = ? AND REFERENCED_TABLE_NAME IS NOT NULL "
                + "ORDER BY TABLE_NAME, CONSTRAINT_NAME, ORDINAL_POSITION";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, database);
            try (ResultSet keys = statement.executeQuery()) {
                while (keys.next()) {
                    String childTable = keys.getString(1);
                    String childColumn = keys.getString(3);
                    String parentTable = keys.getString(4);
                    String parentColumn = keys.getString(5);
                    String query = "SELECT 1 FROM " + identifier(childTable) + " c LEFT JOIN " + identifier(parentTable)
                            + " p ON c." + identifier(childColumn) + "=p." + identifier(parentColumn)
                            + " WHERE c." + identifier(childColumn) + " IS NOT NULL AND p." + identifier(parentColumn) + " IS NULL LIMIT 1";
                    try (Statement check = connection.createStatement(); ResultSet orphan = check.executeQuery(query)) {
                        if (orphan.next()) throw new IOException("Restored database contains an orphaned foreign-key reference.");
                    }
                }
            }
        }
    }

    JsonNode extractAndValidateArchive(Path archive, Path sqlFile) throws Exception {
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            if (zip.size() != 2) {
                throw new IOException("Backup archive must contain only manifest.json and database.sql.");
            }
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                String entryName = entries.nextElement().getName();
                if (entryName.contains("..") || entryName.contains("/") || entryName.contains("\\")
                        || (!"manifest.json".equals(entryName) && !"database.sql".equals(entryName))) {
                    throw new IOException("Backup archive contains a disallowed entry: " + entryName);
                }
            }
            ZipEntry manifestEntry = zip.getEntry("manifest.json");
            ZipEntry sql = zip.getEntry("database.sql");
            if (manifestEntry == null || sql == null) {
                throw new IOException("Backup archive must contain both manifest.json and database.sql.");
            }
            JsonNode manifest;
            try (InputStream input = zip.getInputStream(manifestEntry)) {
                manifest = objectMapper.readTree(input);
            }
            if (!FORMAT_VERSION.equals(manifest.path("formatVersion").asText())) throw new IOException("Unsupported backup format version.");
            try (InputStream input = zip.getInputStream(sql); OutputStream output = Files.newOutputStream(sqlFile, StandardOpenOption.CREATE_NEW)) {
                byte[] buffer = new byte[8192];
                long total = 0;
                int read;
                while ((read = input.read(buffer)) != -1) {
                    total += read;
                    if (total > MAX_ARCHIVE_BYTES) {
                        throw new IOException("SQL payload exceeds the maximum allowed extraction size.");
                    }
                    output.write(buffer, 0, read);
                }
                if (total == 0) {
                    throw new IOException("SQL payload in backup archive is empty.");
                }
            }
            if (!sha256(sqlFile).equalsIgnoreCase(manifest.path("sqlSha256").asText())) throw new IOException("SQL payload checksum does not match the manifest.");
            return manifest;
        }
    }

    private Map<String, Object> readCountMap(JsonNode node) throws IOException {
        if (!node.isObject() || node.isEmpty()) throw new IOException("Backup manifest has no table-count inventory.");
        Map<String, Object> counts = new LinkedHashMap<>();
        node.fields().forEachRemaining(entry -> counts.put(entry.getKey(), entry.getValue().asLong(-1)));
        if (counts.values().stream().anyMatch(value -> Long.parseLong(String.valueOf(value)) < 0)) throw new IOException("Backup manifest contains an invalid table count.");
        return counts;
    }

    private List<String> dumpCommand(DbTarget target) {
        return List.of(mysqldumpPath, "--protocol=TCP", "--host=" + target.host(), "--port=" + target.port(),
                "--user=" + target.username(), "--default-character-set=utf8mb4", "--single-transaction", "--routines",
                "--events", "--triggers", "--hex-blob", "--no-tablespaces", "--set-gtid-purged=OFF", target.database());
    }

    private List<String> mysqlCommand(DbTarget target, String sql) {
        List<String> command = new ArrayList<>(List.of(mysqlPath, "--protocol=TCP", "--host=" + target.host(), "--port=" + target.port(),
                "--user=" + target.username(), "--default-character-set=utf8mb4"));
        if (target.database() != null) command.add("--database=" + target.database());
        if (sql != null) { command.add("--execute"); command.add(sql); }
        return command;
    }

    private void runNative(List<String> command, Path stdin, Path stdoutFile, Path stderrFile) throws Exception {
        ProcessBuilder builder = new ProcessBuilder(command).redirectOutput(stdoutFile.toFile());
        if (stderrFile == null || stderrFile.equals(stdoutFile)) {
            builder.redirectErrorStream(true);
        } else {
            builder.redirectError(stderrFile.toFile());
        }
        if (stdin != null) builder.redirectInput(stdin.toFile());
        DbTarget target = databaseTarget();
        if (target.password() != null && !target.password().isEmpty()) builder.environment().put("MYSQL_PWD", target.password());
        Process process = builder.start();
        if (!process.waitFor(processTimeoutSeconds, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException("Native MySQL utility exceeded its configured timeout.");
        }
        if (process.exitValue() != 0) {
            Path errorSource = (stderrFile != null && Files.exists(stderrFile)) ? stderrFile : stdoutFile;
            String output = Files.exists(errorSource) ? Files.readString(errorSource, StandardCharsets.UTF_8) : "";
            throw new IOException("Native MySQL utility failed with exit code " + process.exitValue() + ": "
                    + output.lines().skip(Math.max(0, output.lines().count() - 8)).reduce("", (a, b) -> a + b + " "));
        }
    }

    private DbTarget databaseTarget() throws SQLException {
        String jdbcUrl;
        String username;
        String password = configuredPassword;
        if (dataSource instanceof HikariDataSource hikari) {
            jdbcUrl = hikari.getJdbcUrl();
            username = hikari.getUsername();
            if (hikari.getPassword() != null) password = hikari.getPassword();
        } else {
            try (Connection connection = dataSource.getConnection()) {
                jdbcUrl = connection.getMetaData().getURL();
                username = connection.getMetaData().getUserName();
            }
        }
        try {
            if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:mysql:")) throw new IllegalArgumentException("Only MySQL databases can use native backups.");
            URI uri = URI.create("http:" + jdbcUrl.substring("jdbc:mysql:".length()));
            String database = uri.getPath() == null ? "" : uri.getPath().replaceFirst("^/", "");
            if (!database.matches("[A-Za-z0-9_]{1,64}")) throw new IllegalArgumentException("Database name is not a supported MySQL identifier.");
            return new DbTarget(uri.getHost(), uri.getPort() > 0 ? uri.getPort() : 3306, database, username, password, jdbcUrl);
        } catch (RuntimeException e) {
            throw new SQLException("Could not derive a safe native MySQL target from the configured datasource.", e);
        }
    }

    private Map<String, Object> readTableCounts(Connection connection) throws SQLException {
        Map<String, Object> counts = new TreeMap<>();
        DatabaseMetaData metadata = connection.getMetaData();
        try (ResultSet tables = metadata.getTables(connection.getCatalog(), null, "%", new String[]{"TABLE"})) {
            while (tables.next()) {
                String name = tables.getString("TABLE_NAME");
                counts.put(name, countRows(connection, name));
            }
        }
        return counts;
    }

    private Set<String> tableNames(Connection connection) throws SQLException {
        Set<String> names = new HashSet<>();
        try (ResultSet tables = connection.getMetaData().getTables(connection.getCatalog(), null, "%", new String[]{"TABLE"})) {
            while (tables.next()) names.add(tables.getString("TABLE_NAME").toLowerCase(Locale.ROOT));
        }
        return names;
    }

    private long countRows(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet count = statement.executeQuery("SELECT COUNT(*) FROM " + identifier(table))) {
            return count.next() ? count.getLong(1) : 0;
        }
    }

    private String schemaVersion(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT version FROM flyway_schema_history WHERE success = TRUE ORDER BY installed_rank DESC LIMIT 1")) {
            return result.next() ? result.getString(1) : "unknown";
        }
    }

    private String applicationVersion() {
        String value = getClass().getPackage().getImplementationVersion();
        return value == null ? "development" : value;
    }

    private void writeArchive(Path archive, Path sqlFile, byte[] manifest) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive, StandardOpenOption.CREATE_NEW))) {
            zip.putNextEntry(new ZipEntry("manifest.json"));
            zip.write(manifest);
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("database.sql"));
            Files.copy(sqlFile, zip);
            zip.closeEntry();
        }
    }

    private String sha256(Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(path)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) > 0) digest.update(buffer, 0, read);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private String identifier(String value) {
        if (value == null || !value.matches("[A-Za-z0-9_]{1,64}")) throw new IllegalArgumentException("Unsafe database identifier.");
        return "`" + value + "`";
    }

    String safeError(Exception error) {
        String message = error.getMessage();
        if (message == null || message.isBlank()) return error.getClass().getSimpleName();
        String sanitized = message
                .replaceAll("(?i)(password|passwd|mysql_pwd)\\s*[=:]\\s*[^\\s]+", "$1=[redacted]")
                .replaceAll("(?i)(--password=)[^\\s]+", "$1[redacted]");
        return sanitized.substring(0, Math.min(900, sanitized.length()));
    }

    private void removeOwnedTemp(Path path) {
        try { Files.deleteIfExists(path); } catch (IOException ignored) { log.warn("Could not remove a temporary backup processing file."); }
    }

    private record DbTarget(String host, int port, String database, String username, String password, String originalJdbcUrl) {
        DbTarget forDatabase(String newDatabase) { return new DbTarget(host, port, newDatabase, username, password, originalJdbcUrl); }
        String jdbcUrlFor(String newDatabase) { return "jdbc:mysql://" + host + ":" + port + "/" + newDatabase + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"; }
    }
}
