package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DataIngestionRunResponse {

    private String id;
    private String source;
    private String sourceVersion;
    private String triggerType;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String status;
    private Integer recordCount;
    private Integer newCount;
    private Integer updatedCount;
    private Integer unchangedCount;
    private Integer rejectedCount;
    private Integer reviewCount;
    private Integer publishedCount;
    private Integer errorCount;
    private String checksum;
    private String errorLog;
    private String createdBy;
}
