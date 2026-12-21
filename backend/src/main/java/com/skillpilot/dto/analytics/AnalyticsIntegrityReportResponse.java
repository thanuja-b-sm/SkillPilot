package com.skillpilot.dto.analytics;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalyticsIntegrityReportResponse {
    private String status; // HEALTHY, WARNING
    private long totalEventsTracked;
    private long futureTimestampCount;
    private long prohibitedKeyDetections;
    private long duplicateIdempotencyCount;
    private List<String> integrityWarnings;
}
