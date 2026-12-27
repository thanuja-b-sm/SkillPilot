package com.skillpilot.service;

import com.skillpilot.entity.AdminAuditLog;
import com.skillpilot.repository.AdminAuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminAuditService {

    private final AdminAuditLogRepository auditLogRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AdminAuditLog record(
            String actorId,
            String actorEmail,
            String action,
            String entityType,
            String entityId,
            String beforeSummary,
            String afterSummary,
            String result,
            String ipAddress
    ) {
        try {
            AdminAuditLog logEntry = AdminAuditLog.builder()
                    .id(UUID.randomUUID().toString())
                    .actorId(actorId != null ? actorId : "system")
                    .actorEmail(actorEmail != null ? actorEmail : "system@skillpilot.io")
                    .action(action)
                    .entityType(entityType)
                    .entityId(entityId)
                    .beforeSummary(beforeSummary)
                    .afterSummary(afterSummary)
                    .result(result != null ? result : "SUCCESS")
                    .ipAddress(ipAddress)
                    .createdAt(LocalDateTime.now())
                    .build();

            AdminAuditLog saved = auditLogRepository.save(logEntry);
            log.info("ADMIN AUDIT [{}]: actor={} entity={}:{} result={}", action, actorEmail, entityType, entityId, result);
            return saved;
        } catch (Exception e) {
            log.error("Failed to write admin audit log: {}", e.getMessage(), e);
            return null;
        }
    }

    @Transactional(readOnly = true)
    public Page<AdminAuditLog> getLogs(Pageable pageable) {
        return auditLogRepository.findAllByOrderByCreatedAtDesc(pageable);
    }

    @Transactional(readOnly = true)
    public List<AdminAuditLog> getRecentLogs() {
        return auditLogRepository.findTop20ByOrderByCreatedAtDesc();
    }
}
