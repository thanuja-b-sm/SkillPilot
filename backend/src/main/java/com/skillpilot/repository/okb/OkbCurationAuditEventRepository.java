package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbCurationAuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OkbCurationAuditEventRepository extends JpaRepository<OkbCurationAuditEvent, String> {
    List<OkbCurationAuditEvent> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(String entityType, String entityId);

    @Query("""
            SELECT e FROM OkbCurationAuditEvent e
            WHERE (:entityType IS NULL OR UPPER(e.entityType) = UPPER(:entityType))
              AND (:entityId IS NULL OR e.entityId = :entityId)
              AND (:actionType IS NULL OR UPPER(e.actionType) = UPPER(:actionType))
            """)
    Page<OkbCurationAuditEvent> findFiltered(
            @Param("entityType") String entityType,
            @Param("entityId") String entityId,
            @Param("actionType") String actionType,
            Pageable pageable);
}
