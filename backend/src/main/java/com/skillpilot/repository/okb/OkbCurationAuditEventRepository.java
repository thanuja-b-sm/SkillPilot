package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbCurationAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OkbCurationAuditEventRepository extends JpaRepository<OkbCurationAuditEvent, String> {
    List<OkbCurationAuditEvent> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(String entityType, String entityId);
}
