package com.skillpilot.repository;

import com.skillpilot.entity.AdminAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AdminAuditLogRepository extends JpaRepository<AdminAuditLog, String> {
    Page<AdminAuditLog> findAllByOrderByCreatedAtDesc(Pageable pageable);
    List<AdminAuditLog> findTop20ByOrderByCreatedAtDesc();
    List<AdminAuditLog> findByEntityTypeOrderByCreatedAtDesc(String entityType);
    List<AdminAuditLog> findByActorIdOrderByCreatedAtDesc(String actorId);
}
