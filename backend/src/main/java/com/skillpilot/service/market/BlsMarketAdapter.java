package com.skillpilot.service.market;

import com.skillpilot.dto.response.DatasetImportPreviewResponse;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Active U.S. Bureau of Labor Statistics (BLS) reference market-data provider.
 *
 * Acquisition model:
 * - Official BLS downloadable release files (OEWS wages/employment and 10-year Employment Projections)
 *   in CSV/TSV format.
 * - Strictly US geography only. Non-US geography rows are rejected so US figures can never be
 *   presented as Sri Lankan or global statistics.
 * - Enforces SOC code format, metric semantics, numeric bounds, date ordering, and duplicate detection.
 * - Preview is strictly read-only; publishing requires explicit review through the ingestion pipeline.
 */
@Component
@Slf4j
public class BlsMarketAdapter implements ExternalDataProvider {

    public static final String SOURCE_NAME = "BLS";
    public static final String DEFAULT_RELEASE = "OEWS-EP-UNSPECIFIED";
    public static final String LICENSE_NOTICE = "U.S. Public Domain — Bureau of Labor Statistics (OEWS / Employment Projections).";

    private static final Pattern SOC_PATTERN = Pattern.compile("^\\d{2}-\\d{4}(?:\\.\\d{2})?$");

    private static final Set<String> ALLOWED_METRICS = Set.of(
            "MEDIAN_SALARY",
            "SALARY_RANGE_LOW",
            "SALARY_RANGE_HIGH",
            "EMPLOYMENT_COUNT",
            "PROJECTED_GROWTH",
            "PROJECTED_ANNUAL_OPENINGS"
    );

    private static final Set<String> PROJECTION_METRICS = Set.of(
            "PROJECTED_GROWTH",
            "PROJECTED_ANNUAL_OPENINGS"
    );

    @Override
    public String sourceCode() {
        return SOURCE_NAME;
    }

    @Override
    public String displayName() {
        return "U.S. Bureau of Labor Statistics (BLS)";
    }

    @Override
    public String acquisitionMode() {
        return "RELEASE_FILE_IMPORT_ONLY";
    }

    @Override
    public boolean isConfigured() {
        return true; // Official release-file import works without API credentials
    }

    @Override
    public List<String> supportedGeographies() {
        return List.of("US");
    }

    @Override
    public DatasetImportPreviewResponse validateAndPreview(InputStream input, String sourceVersion, boolean developmentFixture) {
        return parseReleaseStream(input, sourceVersion, developmentFixture).preview();
    }

    public ParseResult parseReleaseStream(InputStream input, String sourceVersion, boolean developmentFixture) {
        List<BlsObservationRecord> validRecords = new ArrayList<>();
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
                errors.add(issue(0, "file", "Uploaded BLS release file is empty.", ""));
                return buildResult(sourceVersion, developmentFixture, "EMPTY", 0, 0,
                        headers, previewRows, errors, validRecords);
            }
            if (headerLine.startsWith("\uFEFF")) {
                headerLine = headerLine.substring(1);
            }

            char delimiter = headerLine.contains("\t") ? '\t' : ',';
            detectedFormat = delimiter == '\t' ? "BLS_TSV" : "BLS_CSV";
            for (String h : splitDelimitedLine(headerLine, delimiter)) {
                headers.add(normalizeHeader(h));
            }

            int careerIdx = firstIndex(headers, "career_id");
            int socIdx = firstIndex(headers, "soc_code", "occ_code", "occupation_code");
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
            int projIdx = firstIndex(headers, "is_projection");

            if (careerIdx < 0 || socIdx < 0 || metricIdx < 0 || valueIdx < 0 || geoIdx < 0) {
                errors.add(issue(1, "headers",
                        "Missing required BLS columns. Expected at least: career_id, soc_code, metric_type, value, geography.",
                        headerLine));
                return buildResult(sourceVersion, developmentFixture, detectedFormat, 0, 0,
                        headers, previewRows, errors, validRecords);
            }

            String line;
            int rowNumber = 1;
            while ((line = reader.readLine()) != null) {
                rowNumber++;
                if (line.isBlank()) continue;
                totalRows++;

                List<String> cols = splitDelimitedLine(line, delimiter);
                String careerId = col(cols, careerIdx).trim();
                String socCode = col(cols, socIdx).trim();
                String metricType = col(cols, metricIdx).trim().toUpperCase(Locale.ROOT);
                String valueRaw = col(cols, valueIdx).trim();
                String textValue = col(cols, textIdx).trim();
                String unit = col(cols, unitIdx).trim();
                String currency = col(cols, currencyIdx).trim().toUpperCase(Locale.ROOT);
                String geography = col(cols, geoIdx).trim().toUpperCase(Locale.ROOT);
                String startRaw = col(cols, startIdx).trim();
                String endRaw = col(cols, endIdx).trim();
                String sampleRaw = col(cols, sampleIdx).trim();
                String coverage = col(cols, coverageIdx).trim();
                String methodology = col(cols, methodologyIdx).trim();
                String confidence = col(cols, confIdx).trim().toUpperCase(Locale.ROOT);
                String projRaw = col(cols, projIdx).trim();

                if (careerId.isEmpty()) {
                    errors.add(issue(rowNumber, "career_id", "career_id is required.", line));
                    continue;
                }
                if (!SOC_PATTERN.matcher(socCode).matches()) {
                    errors.add(issue(rowNumber, "soc_code", "Invalid SOC code format (expected XX-XXXX or XX-XXXX.XX).", socCode));
                    continue;
                }
                if (!"US".equals(geography)) {
                    errors.add(issue(rowNumber, "geography",
                            "BLS observations must use US geography only. Non-US values are rejected.", geography));
                    continue;
                }
                if (!ALLOWED_METRICS.contains(metricType)) {
                    errors.add(issue(rowNumber, "metric_type",
                            "Unsupported BLS metric_type. Allowed: " + ALLOWED_METRICS, metricType));
                    continue;
                }

                double numericValue;
                try {
                    numericValue = Double.parseDouble(valueRaw);
                    if (!Double.isFinite(numericValue)) {
                        throw new NumberFormatException("Non-finite number");
                    }
                    if (!"PROJECTED_GROWTH".equals(metricType) && numericValue < 0) {
                        errors.add(issue(rowNumber, "value", "Numeric value cannot be negative for " + metricType + ".", valueRaw));
                        continue;
                    }
                } catch (NumberFormatException e) {
                    errors.add(issue(rowNumber, "value", "Invalid numeric value.", valueRaw));
                    continue;
                }

                boolean isSalaryMetric = metricType.contains("SALARY");
                if (isSalaryMetric && !currency.isEmpty() && !"USD".equals(currency)) {
                    errors.add(issue(rowNumber, "currency", "BLS salary observations must use USD currency.", currency));
                    continue;
                }

                LocalDate periodStart = parseDate(startRaw, rowNumber, "period_start", errors);
                LocalDate periodEnd = parseDate(endRaw, rowNumber, "period_end", errors);
                if ((!startRaw.isEmpty() && periodStart == null) || (!endRaw.isEmpty() && periodEnd == null)) {
                    continue;
                }
                if (periodStart != null && periodEnd != null && periodEnd.isBefore(periodStart)) {
                    errors.add(issue(rowNumber, "period_end", "period_end cannot be before period_start.", endRaw));
                    continue;
                }

                Long sampleSize = null;
                if (!sampleRaw.isEmpty()) {
                    try {
                        sampleSize = Long.parseLong(sampleRaw);
                        if (sampleSize < 0) throw new NumberFormatException("Negative sample size");
                    } catch (NumberFormatException e) {
                        errors.add(issue(rowNumber, "sample_size", "Invalid sample_size.", sampleRaw));
                        continue;
                    }
                }

                boolean isProjection = PROJECTION_METRICS.contains(metricType) || "true".equalsIgnoreCase(projRaw);
                if (unit.isEmpty()) {
                    unit = defaultUnitFor(metricType);
                }
                if (isSalaryMetric && currency.isEmpty()) {
                    currency = "USD";
                }

                String dedupeKey = String.join("|", careerId, socCode, metricType, geography,
                        startRaw, endRaw, Double.toString(numericValue));
                if (!seenKeys.add(dedupeKey)) {
                    duplicateCount++;
                    continue;
                }

                BlsObservationRecord rec = BlsObservationRecord.builder()
                        .careerId(careerId)
                        .socCode(socCode)
                        .metricType(metricType)
                        .numericValue(numericValue)
                        .textValue(textValue.isEmpty() ? null : textValue)
                        .unit(unit)
                        .currency(currency.isEmpty() ? null : currency)
                        .geography("US")
                        .periodStart(periodStart)
                        .periodEnd(periodEnd)
                        .sampleSize(sampleSize)
                        .coverage(coverage.isEmpty() ? "NATIONAL" : coverage)
                        .methodology(methodology.isEmpty() ? defaultMethodologyFor(metricType) : methodology)
                        .confidence(confidence.isEmpty() ? (developmentFixture ? "INSUFFICIENT_DATA" : "HIGH") : confidence)
                        .isProjection(isProjection)
                        .build();
                validRecords.add(rec);

                if (previewRows.size() < 20) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("careerId", rec.getCareerId());
                    row.put("socCode", rec.getSocCode());
                    row.put("metricType", rec.getMetricType());
                    row.put("value", rec.getNumericValue());
                    row.put("unit", rec.getUnit());
                    row.put("currency", rec.getCurrency());
                    row.put("geography", rec.getGeography());
                    row.put("periodStart", rec.getPeriodStart() != null ? rec.getPeriodStart().toString() : null);
                    row.put("periodEnd", rec.getPeriodEnd() != null ? rec.getPeriodEnd().toString() : null);
                    row.put("isProjection", rec.getIsProjection());
                    previewRows.add(row);
                }
            }
        } catch (Exception e) {
            errors.add(issue(0, "file", "Failed to parse BLS release file: " + e.getMessage(), ""));
        }

        return buildResult(sourceVersion, developmentFixture, detectedFormat, totalRows, duplicateCount,
                headers, previewRows, errors, validRecords);
    }

    private String defaultUnitFor(String metricType) {
        return switch (metricType) {
            case "MEDIAN_SALARY", "SALARY_RANGE_LOW", "SALARY_RANGE_HIGH" -> "CURRENCY_ANNUAL";
            case "EMPLOYMENT_COUNT" -> "PERSONS";
            case "PROJECTED_GROWTH" -> "PERCENT";
            case "PROJECTED_ANNUAL_OPENINGS" -> "OPENINGS_PER_YEAR";
            default -> "UNIT";
        };
    }

    private String defaultMethodologyFor(String metricType) {
        return switch (metricType) {
            case "PROJECTED_GROWTH" -> "BLS_10YR_EMPLOYMENT_PROJECTIONS";
            case "PROJECTED_ANNUAL_OPENINGS" -> "BLS_10YR_OPENINGS_PROJECTION";
            default -> "BLS_OEWS_SURVEY";
        };
    }

    private LocalDate parseDate(String raw, int rowNumber, String field,
                                List<DatasetImportPreviewResponse.ValidationIssue> errors) {
        if (raw.isEmpty()) return null;
        try {
            return LocalDate.parse(raw);
        } catch (Exception e) {
            errors.add(issue(rowNumber, field, "Invalid ISO date (expected YYYY-MM-DD).", raw));
            return null;
        }
    }

    private ParseResult buildResult(String sourceVersion,
                                    boolean developmentFixture,
                                    String detectedFormat,
                                    int totalRows,
                                    int duplicateCount,
                                    List<String> headers,
                                    List<Map<String, Object>> previewRows,
                                    List<DatasetImportPreviewResponse.ValidationIssue> errors,
                                    List<BlsObservationRecord> validRecords) {
        String effectiveVersion = (sourceVersion != null && !sourceVersion.isBlank()) ? sourceVersion : DEFAULT_RELEASE;

        DatasetImportPreviewResponse preview = DatasetImportPreviewResponse.builder()
                .provider(SOURCE_NAME)
                .sourceVersion(effectiveVersion)
                .dataClassification(developmentFixture ? "DEVELOPMENT_FIXTURE" : "OFFICIAL_RELEASE")
                .developmentFixture(developmentFixture)
                .detectedFormat(detectedFormat)
                .totalRows(totalRows)
                .validRows(validRecords.size())
                .newCount(validRecords.size())
                .updatedCount(0)
                .unchangedCount(0)
                .duplicateCount(duplicateCount)
                .rejectedCount(errors.size())
                .columns(headers)
                .errors(errors)
                .previewRows(previewRows)
                .valid(errors.isEmpty() && !validRecords.isEmpty())
                .build();

        return new ParseResult(preview, validRecords);
    }

    private DatasetImportPreviewResponse.ValidationIssue issue(int row, String field, String message, String rawValue) {
        return DatasetImportPreviewResponse.ValidationIssue.builder()
                .rowNumber(row)
                .field(field)
                .message(message)
                .rawValue(rawValue)
                .build();
    }

    private int firstIndex(List<String> headers, String... candidates) {
        for (String c : candidates) {
            int idx = headers.indexOf(c);
            if (idx >= 0) return idx;
        }
        return -1;
    }

    private String normalizeHeader(String raw) {
        return raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
    }

    private String col(List<String> cols, int idx) {
        return (idx >= 0 && idx < cols.size()) ? cols.get(idx) : "";
    }

    private List<String> splitDelimitedLine(String line, char delimiter) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == delimiter && !inQuotes) {
                result.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        result.add(current.toString());
        return result;
    }

    public record ParseResult(DatasetImportPreviewResponse preview, List<BlsObservationRecord> records) {}

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BlsObservationRecord {
        private String careerId;
        private String socCode;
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
        private Boolean isProjection;
    }
}
