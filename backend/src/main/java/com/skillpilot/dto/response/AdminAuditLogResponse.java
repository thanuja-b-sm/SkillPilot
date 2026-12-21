package com.skillpilot.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminAuditLogResponse {
    private String id;
    private String actorId;
    private String actorEmail;
    private String action;
    private String entityType;
    private String entityId;
    private String beforeSummary;
    private String afterSummary;
    private String result;
    private String ipAddress;
    private LocalDateTime createdAt;
}
