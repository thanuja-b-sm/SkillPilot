package com.skillpilot.dto.analytics;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductEventDto {
    private String id;
    private String eventName;
    private Integer eventVersion;
    private String userId;
    private String sessionId;
    private String occurredAt; // ISO-8601 string
    private String source;     // FRONTEND, BACKEND, SYSTEM
    private String feature;    // AUTH, DISCOVERY, ROADMAP, etc.
    private String entityType;
    private String entityId;
    private Map<String, Object> properties;
    private String idempotencyKey;
    private String correlationId;
}
