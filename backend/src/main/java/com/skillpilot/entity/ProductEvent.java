package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "product_events", indexes = {
        @Index(name = "idx_pe_user_time", columnList = "user_id, occurred_at"),
        @Index(name = "idx_pe_event_time", columnList = "event_name, occurred_at"),
        @Index(name = "idx_pe_feature_time", columnList = "feature, occurred_at"),
        @Index(name = "idx_pe_entity", columnList = "entity_type, entity_id"),
        @Index(name = "idx_pe_occurred_at", columnList = "occurred_at"),
        @Index(name = "idx_pe_idempotency", columnList = "idempotency_key")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductEvent {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "event_name", length = 64, nullable = false)
    private String eventName;

    @Column(name = "event_version", nullable = false)
    @Builder.Default
    private int eventVersion = 1;

    @Column(name = "user_id", length = 36)
    private String userId;

    @Column(name = "session_id", length = 64)
    private String sessionId;

    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;

    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt;

    @Column(name = "source", length = 32, nullable = false)
    private String source; // BACKEND, FRONTEND, SYSTEM, IMPORT

    @Column(name = "feature", length = 32, nullable = false)
    private String feature; // AUTH, DISCOVERY, MATCHES, CAREERS, SKILLS, SKILL_GAP, ROADMAP, RESOURCES, MARKET, AI, SUPPORT, NAVIGATION

    @Column(name = "entity_type", length = 64)
    private String entityType;

    @Column(name = "entity_id", length = 64)
    private String entityId;

    @Column(name = "properties_json", columnDefinition = "TEXT")
    private String propertiesJson;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "schema_version", length = 16, nullable = false)
    @Builder.Default
    private String schemaVersion = "v1.0";

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
