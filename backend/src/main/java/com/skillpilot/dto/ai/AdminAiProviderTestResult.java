package com.skillpilot.dto.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminAiProviderTestResult {
    private String providerId;
    private String status;
    private String message;
    private String model;
    private long latencyMs;
    private LocalDateTime testedAt;
}
