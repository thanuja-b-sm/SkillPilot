package com.skillpilot.dto.response;

import lombok.*;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CsvValidationPreviewResponse {

    private Boolean valid;
    private Integer totalRows;
    private Integer validRows;
    private Integer errorRows;
    private Integer duplicateRows;
    private String detectedSchema; // CAREERS, MARKET_OBSERVATIONS, SKILLS
    private List<String> columns;
    private List<Map<String, Object>> previewData;
    private List<CsvRowError> errors;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CsvRowError {
        private Integer rowNumber;
        private String field;
        private String error;
        private String value;
    }
}
