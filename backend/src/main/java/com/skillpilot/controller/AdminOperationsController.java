package com.skillpilot.controller;

import com.skillpilot.config.FlywayMigrationSafetyConfiguration;
import com.skillpilot.dto.request.MaintenanceModeRequest;
import com.skillpilot.dto.request.BackupRestoreVerificationRequest;
import com.skillpilot.dto.response.AdminAuditLogResponse;
import com.skillpilot.dto.response.DatabaseBackupResponse;
import com.skillpilot.dto.response.SystemErrorResponse;
import com.skillpilot.entity.AdminAuditLog;
import com.skillpilot.entity.DatabaseBackup;
import com.skillpilot.entity.SystemErrorEvent;
import com.skillpilot.entity.SystemMaintenanceState;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.AdminAuditService;
import com.skillpilot.service.DatabaseBackupService;
import com.skillpilot.service.SystemErrorLogService;
import com.skillpilot.service.SystemOperationsService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.flywaydb.core.Flyway;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import javax.sql.DataSource;
import java.io.File;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/operations")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminOperationsController {

    private final SystemOperationsService operationsService;
    private final DatabaseBackupService backupService;
    private final SystemErrorLogService errorLogService;
    private final AdminAuditService auditService;
    private final DataSource dataSource;
    private final Flyway flyway;

    // --- DATABASE SAFETY STATUS ---
    @GetMapping("/database-safety")
    public ResponseEntity<FlywayMigrationSafetyConfiguration.DatabaseSafetyReport> getDatabaseSafetyStatus() {
        return ResponseEntity.ok(FlywayMigrationSafetyConfiguration.inspectReadOnly(dataSource, flyway));
    }

    // --- SYSTEM HEALTH & METRICS ---
    @GetMapping("/health")
    public ResponseEntity<SystemOperationsService.SystemHealthStatus> getSystemHealth() {
        return ResponseEntity.ok(operationsService.getSystemHealth());
    }

    @GetMapping("/metrics")
    public ResponseEntity<SystemOperationsService.SystemMetricsSummary> getMetricsSummary() {
        return ResponseEntity.ok(operationsService.getMetricsSummary());
    }

    // --- MAINTENANCE MODE ---
    @GetMapping("/maintenance")
    public ResponseEntity<SystemMaintenanceState> getMaintenanceState() {
        return ResponseEntity.ok(operationsService.getMaintenanceState());
    }

    @PostMapping("/maintenance")
    public ResponseEntity<SystemMaintenanceState> setMaintenanceMode(
            @Valid @RequestBody MaintenanceModeRequest req,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        SystemMaintenanceState state = operationsService.setMaintenanceMode(
                req.getIsMaintenanceMode(),
                req.getMessage(),
                user != null ? user.getUser() : null,
                request.getRemoteAddr()
        );
        return ResponseEntity.ok(state);
    }

    // --- RESTART REQUEST ---
    @PostMapping("/restart")
    public ResponseEntity<Map<String, Object>> requestRestart(
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(operationsService.requestSystemRestart(
                user != null ? user.getUser() : null,
                request.getRemoteAddr()
        ));
    }

    // --- ERROR CENTER ---
    @GetMapping("/errors")
    public ResponseEntity<Page<SystemErrorResponse>> getSystemErrors(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<SystemErrorEvent> events = errorLogService.getErrors(pageable);
        return ResponseEntity.ok(events.map(this::toErrorResponse));
    }

    @PutMapping("/errors/{errorId}/resolve")
    public ResponseEntity<SystemErrorResponse> resolveError(
            @PathVariable String errorId,
            @AuthenticationPrincipal SecurityUser user
    ) {
        SystemErrorEvent resolved = errorLogService.resolveError(
                errorId,
                user != null ? user.getId() : "system"
        );
        return ResponseEntity.ok(toErrorResponse(resolved));
    }

    // --- AUDIT LOGS ---
    @GetMapping("/audit-logs")
    public ResponseEntity<Page<AdminAuditLogResponse>> getAuditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        Page<AdminAuditLog> logs = auditService.getLogs(pageable);
        return ResponseEntity.ok(logs.map(this::toAuditResponse));
    }

    // --- DATABASE BACKUPS ---
    @GetMapping("/backups")
    public ResponseEntity<List<DatabaseBackupResponse>> getAllBackups() {
        return ResponseEntity.ok(backupService.getAllBackups());
    }

    @PostMapping("/backups")
    public ResponseEntity<DatabaseBackupResponse> createBackup(
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        DatabaseBackupResponse backup = backupService.createBackup(
                user != null ? user.getUser() : null,
                request.getRemoteAddr()
        );
        return new ResponseEntity<>(backup, HttpStatus.CREATED);
    }

    @PostMapping("/backups/{backupId}/verify-restore")
    public ResponseEntity<DatabaseBackupResponse> verifyBackupRestore(
            @PathVariable String backupId,
            @Valid @RequestBody BackupRestoreVerificationRequest request,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(backupService.verifyRestore(backupId, user.getUser(), servletRequest.getRemoteAddr()));
    }

    @GetMapping("/backups/{backupId}/download")
    public ResponseEntity<Resource> downloadBackup(@PathVariable String backupId) {
        File file = backupService.getBackupFile(backupId);
        FileSystemResource resource = new FileSystemResource(file);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + file.getName() + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(file.length())
                .body(resource);
    }

    @GetMapping("/backups/restore-check")
    public ResponseEntity<Map<String, Object>> checkRestorePolicy() {
        return ResponseEntity.ok(backupService.checkRestoreStatus());
    }

    // --- MAPPERS ---
    private SystemErrorResponse toErrorResponse(SystemErrorEvent e) {
        return SystemErrorResponse.builder()
                .id(e.getId())
                .timestamp(e.getTimestamp())
                .httpStatus(e.getHttpStatus())
                .errorCode(e.getErrorCode())
                .endpoint(e.getEndpoint())
                .httpMethod(e.getHttpMethod())
                .errorType(e.getErrorType())
                .safeMessage(e.getSafeMessage())
                .stackTraceSnippet(e.getStackTraceSnippet())
                .userId(e.getUserId())
                .isResolved(e.getIsResolved())
                .resolvedAt(e.getResolvedAt())
                .resolvedBy(e.getResolvedBy())
                .build();
    }

    private AdminAuditLogResponse toAuditResponse(AdminAuditLog a) {
        return AdminAuditLogResponse.builder()
                .id(a.getId())
                .actorId(a.getActorId())
                .actorEmail(a.getActorEmail())
                .action(a.getAction())
                .entityType(a.getEntityType())
                .entityId(a.getEntityId())
                .beforeSummary(a.getBeforeSummary())
                .afterSummary(a.getAfterSummary())
                .result(a.getResult())
                .ipAddress(a.getIpAddress())
                .createdAt(a.getCreatedAt())
                .build();
    }
}
