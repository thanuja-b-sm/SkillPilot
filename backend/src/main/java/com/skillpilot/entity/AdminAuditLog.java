package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "admin_audit_logs", indexes = {
    @Index(name = "idx_aal_entity", columnList = "entity_type, entity_id"),
    @Index(name = "idx_aal_actor", columnList = "actor_id"),
    @Index(name = "idx_aal_created", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminAuditLog {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "actor_id", nullable = false, length = 36)
    private String actorId;

    @Column(name = "actor_email", nullable = false, length = 100)
    private String actorEmail;

    @Column(nullable = false, length = 50)
    private String action; // CREATE, UPDATE, DEACTIVATE, RESTORE, VERIFY, ARCHIVE, CONFIG_PUBLISH, etc.

    @Column(name = "entity_type", nullable = false, length = 50)
    private String entityType; // CAREER, SKILL, REQUIREMENT, QUESTION, RESOURCE, USER, CONFIG, SYSTEM

    @Column(name = "entity_id", length = 100)
    private String entityId;

    @Column(name = "before_summary", columnDefinition = "TEXT")
    private String beforeSummary;

    @Column(name = "after_summary", columnDefinition = "TEXT")
    private String afterSummary;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String result = "SUCCESS"; // SUCCESS, FAILURE

    @Column(name = "ip_address", length = 50)
    private String ipAddress;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
