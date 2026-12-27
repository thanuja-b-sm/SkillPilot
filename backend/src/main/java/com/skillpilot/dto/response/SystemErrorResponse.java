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
public class SystemErrorResponse {
    private String id;
    private LocalDateTime timestamp;
    private int httpStatus;
    private String errorCode;
    private String endpoint;
    private String httpMethod;
    private String errorType;
    private String safeMessage;
    private String stackTraceSnippet;
    private String userId;
    private Boolean isResolved;
    private LocalDateTime resolvedAt;
    private String resolvedBy;
}
