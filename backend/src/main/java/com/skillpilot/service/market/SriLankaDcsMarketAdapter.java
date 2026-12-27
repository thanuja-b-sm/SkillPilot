package com.skillpilot.service.market;

import com.skillpilot.dto.response.DatasetImportPreviewResponse;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

/**
 * Active Sri Lanka labour-market context provider for Department of Census and Statistics (DCS).
 *
 * Acquisition model:
 * - Official DCS Labour Force Survey (LFS) and SLSCO-08 releases published as downloadable files.
 * - DCS does not expose a verified live JSON API; no synthetic API connection is claimed.
 * - Strictly rejects non-LK geography so foreign figures are never represented as Sri Lankan data.
 */
@Component
@Slf4j
public class SriLankaDcsMarketAdapter implements ExternalDataProvider {

    public static final String SOURCE_NAME = "DCS";
    public static final String DEFAULT_RELEASE = "LFS-UNSPECIFIED";
    private static final Set<String> ALLOWED_METRICS = Set.of(
            "MEDIAN_SALARY",
            "SALARY_RANGE_LOW",
            "SALARY_RANGE_HIGH",
            "EMPLOYMENT_COUNT",
            "EMPLOYMENT_TREND",
            "UNEMPLOYMENT_RATE",
            "LABOUR_FORCE_PARTICIPATION"
    );

    @Value("${dcs.release-directory:}")
    private String releaseDirectory;

    @Value("${dcs.default-series:Labour Force Survey}")
    private String defaultSeries;

    @Override
    public String sourceCode() {
        return SOURCE_NAME;
    }

    @Override
    public String displayName() {
        return "Sri Lanka Department of Census and Statistics (DCS)";
    }

    @Override
    public String acquisitionMode() {
        return "RELEASE_FILE_IMPORT_ONLY";
    }

    @Override
    public boolean isConfigured() {
        return true; // Local reviewed file import requires no external API key
    }

    @Override
    public List<String> supportedGeographies() {
        return List.of("LK");
    }

    @Override
    public DatasetImportPreviewResponse validateAndPreview(InputStream input, String sourceVersion, boolean developmentFixture) {
        return parseReleaseStream(input, sourceVersion, developmentFixture).preview();
    }

    public ParseResult parseReleaseStream(InputStream input, String sourceVersion, boolean developmentFixture) {
        List<DcsObservationRecord> validRecords = new ArrayList<>();
        List<DatasetImportPreviewResponse.ValidationIssue> errors = new ArrayList<>();
        List<Map<String, Object>> previewRows = new ArrayList<>();
        List<String> headers = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();

        int totalRows = 0;
        int duplicateCount = 0;
        String detectedFormat = "UNKNOWN";

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null || headerLine.isBlank()) {
                errors.add(issue(0, "file", "Uploaded DCS release file is empty.", ""));
                return buildResult(sourceVersion, developmentFixture, "EMPTY", 0, 0,
                        headers, previewRows, errors, validRecords);
            }
            if (headerLine.startsWith("\uFEFF")) {
                headerLine = headerLine.substring(1);
            }

            char delimiter = headerLine.contains("\t") ? '\t' : ',';
            detectedFormat = delimiter == '\t' ? "DCS_TSV" : "DCS_CSV";
            for (String h : splitDelimitedLine(headerLine, delimiter)) {
                headers.add(normalizeHeader(h));
            }

            int careerIdx = firstIndex(headers, "career_id");
            int slscoIdx = firstIndex(headers, "slsco_code", "slsco_08", "occupation_code");
            int metricIdx = firstIndex(headers, "metric_type");
            int valueIdx = firstIndex(headers, "value", "numeric_value");
            int textIdx = firstIndex(headers, "text_value");
            int unitIdx = firstIndex(headers, "unit");
            int currencyIdx = firstIndex(headers, "currency");
            int geoIdx = firstIndex(headers, "geography");
            int startIdx = firstIndex(headers, "period_start");
            int endIdx = firstIndex(headers, "period_end");
            int sampleIdx = firstIndex(headers, "sample_size");
            int coverageIdx = firstIndex(headers, "coverage");
            int methodologyIdx = firstIndex(headers, "methodology");
            int confIdx = firstIndex(headers, "confidence");

            if (careerIdx < 0 || metricIdx < 0 || valueIdx < 0 || geoIdx < 0) {
                errors.add(issue(1, "headers",
                        "Missing required DCS columns. Expected career_id, metric_type, value, and geography.",
                        headerLine));
                return buildResult(sourceVersion, developmentFixture, detectedFormat, 0, 0,
                        headers, previewRows, errors, validRecords);
            }

            String line;
            int rowNum = 1;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                rowNum++;
                totalRows++;
                String[] parts = splitDelimitedLine(line, delimiter);

                String careerId = valueAt(parts, careerIdx);
                String slscoCode = slscoIdx >= 0 ? valueAt(parts, slscoIdx) : "";
                String metricType = valueAt(parts, metricIdx).toUpperCase(Locale.ROOT);
                String valueRaw = valueAt(parts, valueIdx);
                String textValue = textIdx >= 0 ? valueAt(parts, textIdx) : null;
                String unit = unitIdx >= 0 ? valueAt(parts, unitIdx) : "";
                String currency = currencyIdx >= 0 ? valueAt(parts, currencyIdx).toUpperCase(Locale.ROOT) : null;
                String geography = valueAt(parts, geoIdx).toUpperCase(Locale.ROOT);
                String startRaw = startIdx >= 0 ? valueAt(parts, startIdx) : "";
                String endRaw = endIdx >= 0 ? valueAt(parts, endIdx) : "";
                String sampleRaw = sampleIdx >= 0 ? valueAt(parts, sampleIdx) : "";
                String coverage = coverageIdx >= 0 ? valueAt(parts, coverageIdx) : "NATIONAL";
                String methodology = methodologyIdx >= 0 ? valueAt(parts, methodologyIdx) : "DCS_LABOUR_FORCE_SURVEY";
                String confidence = confIdx >= 0 ? valueAt(parts, confIdx).toUpperCase(Locale.ROOT) : "MEDIUM";

                boolean rowInvalid = false;
                if (careerId.isBlank()) {
                    errors.add(issue(rowNum, "career_id", "career_id is required.", careerId));
                    rowInvalid = true;
                }
                if (!"LK".equals(geography)) {
                    errors.add(issue(rowNum, "geography", "DCS observations must have geography=LK. Foreign values are rejected.", geography));
                    rowInvalid = true;
                }
                if (!ALLOWED_METRICS.contains(metricType)) {
                    errors.add(issue(rowNum, "metric_type", "Unsupported DCS metric_type. Allowed: " + ALLOWED_METRICS, metricType));
                    rowInvalid = true;
                }

                Double numericValue = null;
                if (valueRaw.isBlank()) {
                    errors.add(issue(rowNum, "value", "Numeric value is required.", valueRaw));
                    rowInvalid = true;
                } else {
                    try {
                        numericValue = Double.parseDouble(valueRaw);
                    } catch (NumberFormatException e) {
                        errors.add(issue(rowNum, "value", "Value must be numeric.", valueRaw));
                        rowInvalid = true;
                    }
                }

                LocalDate periodStart = parseDate(startRaw, rowNum, "period_start", errors);
                LocalDate periodEnd = parseDate(endRaw, rowNum, "period_end", errors);
                if (!startRaw.isBlank() && periodStart == null) rowInvalid = true;
                if (!endRaw.isBlank() && periodEnd == null) rowInvalid = true;
                if (periodStart != null && periodEnd != null && periodEnd.isBefore(periodStart)) {
                    errors.add(issue(rowNum, "period_end", "period_end cannot be earlier than period_start.", endRaw));
                    rowInvalid = true;
                }

                Long sampleSize = null;
                if (!sampleRaw.isBlank()) {
                    try {
                        sampleSize = Long.parseLong(sampleRaw);
                        if (sampleSize < 0) {
                            errors.add(issue(rowNum, "sample_size", "sample_size cannot be negative.", sampleRaw));
                            rowInvalid = true;
                        }
                    } catch (NumberFormatException e) {
                        errors.add(issue(rowNum, "sample_size", "sample_size must be a whole number.", sampleRaw));
                        rowInvalid = true;
                    }
                }

                String dedupeKey = careerId + "|" + metricType + "|" + startRaw + "|" + endRaw;
                if (!rowInvalid && !seenKeys.add(dedupeKey)) {
                    duplicateCount++;
                    errors.add(issue(rowNum, "duplicate", "Duplicate observation in DCS release file for same career/metric/period.", dedupeKey));
                    rowInvalid = true;
                }

                if (previewRows.size() < 20) {
                    Map<String, Object> preview = new LinkedHashMap<>();
                    preview.put("career_id", careerId);
                    preview.put("slsco_code", slscoCode);
                    preview.put("metric_type", metricType);
                    preview.put("value", numericValue);
                    preview.put("currency", currency);
                    preview.put("geography", geography);
                    preview.put("period", startRaw + (endRaw.isBlank() ? "" : " to " + endRaw));
                    preview.put("status", rowInvalid ? "REJECTED" : "VALID");
                    previewRows.add(preview);
                }

                if (!rowInvalid) {
                    validRecords.add(DcsObservationRecord.builder()
                            .careerId(careerId)
                            .slscoCode(slscoCode.isBlank() ? null : slscoCode)
                            .metricType(metricType)
                            .numericValue(numericValue)
                            .textValue(textValue != null && !textValue.isBlank() ? textValue : null)
                            .unit(unit.isBlank() ? "UNSPECIFIED" : unit)
                            .currency(currency != null && !currency.isBlank() ? currency : null)
                            .geography("LK")
                            .periodStart(periodStart)
                            .periodEnd(periodEnd)
                            .sampleSize(sampleSize)
                            .coverage(coverage.isBlank() ? "NATIONAL" : coverage)
                            .methodology(developmentFixture ? "DEVELOPMENT_FIXTURE" : methodology)
                            .confidence(confidence.isBlank() ? "MEDIUM" : confidence)
                            .build());
                }
            }
        } catch (Exception e) {
            log.error("Failed to parse DCS release file: {}", e.getMessage());
            errors.add(issue(0, "parse", "Failed to parse DCS release file: " + e.getMessage(), ""));
        }

        return buildResult(sourceVersion, developmentFixture, detectedFormat, totalRows, duplicateCount,
                headers, previewRows, errors, validRecords);
    }

    private ParseResult buildResult(String sourceVersion, boolean developmentFixture, String format,
                                    int totalRows, int duplicateCount, List<String> headers,
                                    List<Map<String, Object>> previewRows,
                                    List<DatasetImportPreviewResponse.ValidationIssue> errors,
                                    List<DcsObservationRecord> validRecords) {
        String effectiveVersion = (sourceVersion != null && !sourceVersion.isBlank()) ? sourceVersion : DEFAULT_RELEASE;
        String classification = developmentFixture ? "DEVELOPMENT_FIXTURE" : "OFFICIAL_RELEASE";
        DatasetImportPreviewResponse preview = DatasetImportPreviewResponse.builder()
                .provider(SOURCE_NAME)
                .sourceVersion(effectiveVersion)
                .dataClassification(classification)
                .developmentFixture(developmentFixture)
                .valid(errors.isEmpty() && !validRecords.isEmpty())
                .detectedFormat(format)
                .totalRows(totalRows)
                .validRows(validRecords.size())
                .duplicateCount(duplicateCount)
                .rejectedCount(Math.max(0, totalRows - validRecords.size()))
                .columns(headers)
                .previewRows(previewRows)
                .errors(errors)
                .build();
        return new ParseResult(preview, validRecords);
    }

    private static LocalDate parseDate(String raw, int rowNum, String field,
                                       List<DatasetImportPreviewResponse.ValidationIssue> errors) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception e) {
            errors.add(issue(rowNum, field, "Invalid date format (expected YYYY-MM-DD).", raw));
            return null;
        }
    }

    private static String normalizeHeader(String header) {
        return header.trim().replace("\"", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_|_$", "");
    }

    private static int firstIndex(List<String> headers, String... candidates) {
        for (String c : candidates) {
            int idx = headers.indexOf(c);
            if (idx >= 0) return idx;
        }
        return -1;
    }

    private static String valueAt(String[] parts, int index) {
        if (index < 0 || index >= parts.length || parts[index] == null) return "";
        return parts[index].trim();
    }

    private static String[] splitDelimitedLine(String line, char delimiter) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == delimiter && !inQuotes) {
                tokens.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        tokens.add(current.toString().trim());
        return tokens.toArray(new String[0]);
    }

    private static DatasetImportPreviewResponse.ValidationIssue issue(int row, String field, String message, String raw) {
        return DatasetImportPreviewResponse.ValidationIssue.builder()
                .rowNumber(row).field(field).message(message).rawValue(raw).build();
    }

    public record ParseResult(DatasetImportPreviewResponse preview, List<DcsObservationRecord> records) {}

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DcsObservationRecord {
        private String careerId;
        private String slscoCode;
        private String metricType;
        private Double numericValue;
        private String textValue;
        private String unit;
        private String currency;
        private String geography;
        private LocalDate periodStart;
        private LocalDate periodEnd;
        private Long sampleSize;
        private String coverage;
        private String methodology;
        private String confidence;
    }
}
