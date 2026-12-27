package com.skillpilot.service;

import com.skillpilot.entity.SystemErrorEvent;
import com.skillpilot.repository.SystemErrorEventRepository;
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
public class SystemErrorLogService {

    private final SystemErrorEventRepository errorEventRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void captureError(
            int httpStatus,
            String errorCode,
            String endpoint,
            String httpMethod,
            String errorType,
            String safeMessage,
            String stackTraceSnippet,
            String userId
    ) {
        try {
            SystemErrorEvent event = SystemErrorEvent.builder()
                    .id(UUID.randomUUID().toString())
                    .timestamp(LocalDateTime.now())
                    .httpStatus(httpStatus)
                    .errorCode(errorCode != null ? errorCode : "SERVER_ERROR")
                    .endpoint(endpoint != null ? endpoint : "unknown")
                    .httpMethod(httpMethod != null ? httpMethod : "GET")
                    .errorType(errorType != null ? errorType : "Exception")
                    .safeMessage(safeMessage != null ? safeMessage : "An unexpected error occurred.")
                    .stackTraceSnippet(stackTraceSnippet)
                    .userId(userId)
                    .isResolved(false)
                    .build();

            errorEventRepository.save(event);
        } catch (Exception e) {
            log.error("Failed to capture system error event: {}", e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public Page<SystemErrorEvent> getErrors(Pageable pageable) {
        return errorEventRepository.findAllByOrderByTimestampDesc(pageable);
    }

    @Transactional(readOnly = true)
    public List<SystemErrorEvent> getRecentErrors() {
        return errorEventRepository.findTop20ByOrderByTimestampDesc();
    }

    @Transactional
    public SystemErrorEvent resolveError(String errorId, String adminId) {
        SystemErrorEvent event = errorEventRepository.findById(errorId)
                .orElseThrow(() -> new IllegalArgumentException("Error event not found: " + errorId));
        event.setIsResolved(true);
        event.setResolvedAt(LocalDateTime.now());
        event.setResolvedBy(adminId);
        return errorEventRepository.save(event);
    }
}
