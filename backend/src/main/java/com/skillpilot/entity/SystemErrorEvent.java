package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "system_error_events", indexes = {
    @Index(name = "idx_see_status", columnList = "http_status"),
    @Index(name = "idx_see_resolved", columnList = "is_resolved"),
    @Index(name = "idx_see_timestamp", columnList = "timestamp")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemErrorEvent {

    @Id
    @Column(length = 36)
    private String id;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime timestamp;

    @Column(name = "http_status", nullable = false)
    private Integer httpStatus;

    @Column(name = "error_code", nullable = false, length = 50)
    private String errorCode;

    @Column(nullable = false, length = 255)
    private String endpoint;

    @Column(name = "http_method", nullable = false, length = 10)
    private String httpMethod;

    @Column(name = "error_type", nullable = false, length = 100)
    private String errorType;

    @Column(name = "safe_message", nullable = false, columnDefinition = "TEXT")
    private String safeMessage;

    @Column(name = "stack_trace_snippet", columnDefinition = "TEXT")
    private String stackTraceSnippet;

    @Column(name = "user_id", length = 36)
    private String userId;

    @Column(name = "is_resolved", nullable = false)
    @Builder.Default
    private Boolean isResolved = false;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by", length = 36)
    private String resolvedBy;
}
