package com.skillpilot.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DatasetImportPreviewResponse {
    private String provider;
    private String sourceVersion;
    private String dataClassification; // OFFICIAL_RELEASE or DEVELOPMENT_FIXTURE
    private boolean developmentFixture;
    private boolean valid;
    private String detectedFormat;
    private int totalRows;
    private int validRows;
    private int newCount;
    private int updatedCount;
    private int unchangedCount;
    private int duplicateCount;
    private int rejectedCount;
    private String payloadSha256;
    private List<String> columns;
    private List<Map<String, Object>> previewRows;
    private List<ValidationIssue> errors;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ValidationIssue {
        private int rowNumber;
        private String field;
        private String message;
        private String rawValue;
    }
}
