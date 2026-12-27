package com.skillpilot.service.market;

import com.skillpilot.dto.request.MarketObservationCreateRequest;
import com.skillpilot.dto.response.CsvValidationPreviewResponse;
import com.skillpilot.entity.DataIngestionRun;
import com.skillpilot.entity.StagedCareerRecord;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.DataIngestionRunRepository;
import com.skillpilot.repository.StagedCareerRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class CsvImportService {

    private final StagedCareerRecordRepository stagedRecordRepository;
    private final DataIngestionRunRepository runRepository;
    private final CareerRepository careerRepository;
    private final MarketIntelligenceService marketIntelligenceService;

    public CsvValidationPreviewResponse validateCsvFile(InputStream is, String filename) {
        List<CsvValidationPreviewResponse.CsvRowError> errors = new ArrayList<>();
        List<Map<String, Object>> previewRows = new ArrayList<>();
        List<String> headers = new ArrayList<>();
        String detectedSchema = "UNKNOWN";

        int totalRows = 0;
        int validRows = 0;
        int duplicateRows = 0;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null || headerLine.isBlank()) {
                errors.add(new CsvValidationPreviewResponse.CsvRowError(0, "file", "Uploaded CSV file is empty", ""));
                return CsvValidationPreviewResponse.builder()
                        .valid(false)
                        .totalRows(0)
                        .validRows(0)
                        .errorRows(1)
                        .duplicateRows(0)
                        .detectedSchema("EMPTY")
                        .columns(Collections.emptyList())
                        .previewData(Collections.emptyList())
                        .errors(errors)
                        .build();
            }

            String[] rawHeaders = headerLine.split(",");
            for (String h : rawHeaders) {
                headers.add(h.trim().replace("\"", ""));
            }

            // Schema Detection
            if (headers.contains("title") && (headers.contains("external_id") || headers.contains("description"))) {
                detectedSchema = "CAREERS";
            } else if (headers.contains("metric_type") && (headers.contains("value") || headers.contains("career_id"))) {
                detectedSchema = "MARKET_OBSERVATIONS";
            } else if (headers.contains("name") && headers.contains("category")) {
                detectedSchema = "SKILLS";
            } else {
                detectedSchema = "CUSTOM_GENERIC";
            }

            Set<String> seenIdentifiers = new HashSet<>();
            String line;
            int rowNum = 1;

            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                totalRows++;
                rowNum++;

                String[] parts = parseCsvLine(line);
                Map<String, Object> rowMap = new LinkedHashMap<>();

                for (int i = 0; i < headers.size(); i++) {
                    String col = headers.get(i);
                    String val = (i < parts.length) ? parts[i].trim() : "";
                    rowMap.put(col, val);
                }

                // Row-level validation
                boolean rowHasError = false;

                if ("CAREERS".equals(detectedSchema)) {
                    String title = (String) rowMap.get("title");
                    String desc = (String) rowMap.get("description");
                    String extId = (String) rowMap.get("external_id");

                    if (title == null || title.isBlank()) {
                        errors.add(new CsvValidationPreviewResponse.CsvRowError(rowNum, "title", "Title is required", title));
                        rowHasError = true;
                    }
                    if (desc == null || desc.isBlank()) {
                        errors.add(new CsvValidationPreviewResponse.CsvRowError(rowNum, "description", "Description is required", desc));
                        rowHasError = true;
                    }
                    if (extId != null && !extId.isBlank()) {
                        if (seenIdentifiers.contains(extId)) {
                            duplicateRows++;
                            errors.add(new CsvValidationPreviewResponse.CsvRowError(rowNum, "external_id", "Duplicate external_id in file", extId));
                            rowHasError = true;
                        } else {
                            seenIdentifiers.add(extId);
                        }
                    }
                } else if ("MARKET_OBSERVATIONS".equals(detectedSchema)) {
                    String careerId = (String) rowMap.get("career_id");
                    String metricType = (String) rowMap.get("metric_type");
                    String valStr = (String) rowMap.get("value");

                    if (careerId == null || careerId.isBlank()) {
                        errors.add(new CsvValidationPreviewResponse.CsvRowError(rowNum, "career_id", "Career ID is required", careerId));
                        rowHasError = true;
                    }
                    if (metricType == null || metricType.isBlank()) {
                        errors.add(new CsvValidationPreviewResponse.CsvRowError(rowNum, "metric_type", "Metric type is required", metricType));
                        rowHasError = true;
                    }
                    if (valStr != null && !valStr.isBlank()) {
                        try {
                            Double.parseDouble(valStr);
                        } catch (NumberFormatException nfe) {
                            errors.add(new CsvValidationPreviewResponse.CsvRowError(rowNum, "value", "Value must be a valid number", valStr));
                            rowHasError = true;
                        }
                    }
                }

                if (!rowHasError) {
                    validRows++;
                }
                if (previewRows.size() < 10) {
                    previewRows.add(rowMap);
                }
            }
        } catch (Exception e) {
            log.error("CSV validation failed: {}", e.getMessage(), e);
            errors.add(new CsvValidationPreviewResponse.CsvRowError(0, "parse", "Failed to parse CSV: " + e.getMessage(), ""));
        }

        return CsvValidationPreviewResponse.builder()
                .valid(errors.isEmpty())
                .totalRows(totalRows)
                .validRows(validRows)
                .errorRows(errors.size())
                .duplicateRows(duplicateRows)
                .detectedSchema(detectedSchema)
                .columns(headers)
                .previewData(previewRows)
                .errors(errors)
                .build();
    }

    @Transactional
    public Map<String, Object> applyValidatedCsv(InputStream is, String schemaType, String adminEmail) {
        int stagedCount = 0;
        int observationsCount = 0;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null) return Collections.emptyMap();

            List<String> headers = Arrays.stream(headerLine.split(","))
                    .map(h -> h.trim().replace("\"", ""))
                    .toList();

            if ("CAREERS".equalsIgnoreCase(schemaType)) {
                DataIngestionRun run = DataIngestionRun.builder()
                        .id(UUID.randomUUID().toString())
                        .source("CSV_IMPORT")
                        .sourceVersion("Uploaded " + LocalDateTime.now().toLocalDate())
                        .triggerType("CSV_UPLOAD")
                        .status("COMPLETED")
                        .startedAt(LocalDateTime.now())
                        .completedAt(LocalDateTime.now())
                        .createdBy(adminEmail != null ? adminEmail : "admin@skillpilot.io")
                        .build();
                run = runRepository.save(run);

                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.trim().isEmpty()) continue;
                    String[] parts = parseCsvLine(line);
                    Map<String, String> row = mapRow(headers, parts);

                    String title = row.getOrDefault("title", "Untitled Career");
                    String extId = row.getOrDefault("external_id", "CSV-" + UUID.randomUUID().toString().substring(0, 8));
                    String category = row.getOrDefault("category", "Technology");
                    String desc = row.getOrDefault("description", "Imported career via CSV.");
                    String source = row.getOrDefault("external_source", "CSV_IMPORT");

                    StagedCareerRecord staged = StagedCareerRecord.builder()
                            .id(UUID.randomUUID().toString())
                            .ingestionRun(run)
                            .source(source)
                            .sourceExternalId(extId)
                            .sourceTitle(title)
                            .proposedCareerId("career-" + title.toLowerCase().replaceAll("[^a-z0-9]+", "-"))
                            .proposedTitle(title)
                            .proposedCategory(category)
                            .proposedDescription(desc)
                            .changeType("NEW")
                            .reviewStatus("PENDING_REVIEW")
                            .mappingStatus("UNMAPPED")
                            .confidence("HIGH")
                            .stagedSkillsJson("[]")
                            .stagedAliasesJson("[]")
                            .diffSummaryJson("{\"status\":\"CSV_UPLOAD_STAGED\"}")
                            .createdAt(LocalDateTime.now())
                            .build();

                    stagedRecordRepository.save(staged);
                    stagedCount++;
                }

                run.setRecordCount(stagedCount);
                run.setNewCount(stagedCount);
                run.setReviewCount(stagedCount);
                runRepository.save(run);

            } else if ("MARKET_OBSERVATIONS".equalsIgnoreCase(schemaType)) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.trim().isEmpty()) continue;
                    String[] parts = parseCsvLine(line);
                    Map<String, String> row = mapRow(headers, parts);

                    String careerId = row.get("career_id");
                    if (careerId != null && careerRepository.existsById(careerId)) {
                        Double val = null;
                        try {
                            if (row.get("value") != null && !row.get("value").isBlank()) {
                                val = Double.parseDouble(row.get("value"));
                            }
                        } catch (Exception ignored) {}

                        LocalDate pStart = null;
                        LocalDate pEnd = null;
                        try {
                            if (row.get("period_start") != null && !row.get("period_start").isBlank()) {
                                pStart = LocalDate.parse(row.get("period_start").trim());
                            }
                            if (row.get("period_end") != null && !row.get("period_end").isBlank()) {
                                pEnd = LocalDate.parse(row.get("period_end").trim());
                            }
                        } catch (Exception ignored) {}

                        Long sampleSize = null;
                        try {
                            if (row.get("sample_size") != null && !row.get("sample_size").isBlank()) {
                                sampleSize = Long.parseLong(row.get("sample_size").trim());
                            }
                        } catch (Exception ignored) {}

                        marketIntelligenceService.recordObservation(MarketObservationCreateRequest.builder()
                                .careerId(careerId)
                                .source(row.getOrDefault("source", "CSV_IMPORT"))
                                .metricType(row.getOrDefault("metric_type", "MEDIAN_SALARY"))
                                .numericValue(val)
                                .unit(row.get("unit"))
                                .currency(row.get("currency"))
                                .geography(row.getOrDefault("geography", "GLOBAL"))
                                .periodStart(pStart)
                                .periodEnd(pEnd)
                                .sampleSize(sampleSize)
                                .methodology(row.getOrDefault("methodology", "ADMIN_CSV_IMPORT"))
                                .confidence("HIGH")
                                .build());
                        observationsCount++;
                    }
                }
            }
        } catch (Exception e) {
            log.error("Failed to apply CSV import: {}", e.getMessage(), e);
        }

        Map<String, Object> res = new HashMap<>();
        res.put("status", "SUCCESS");
        res.put("stagedCareersCount", stagedCount);
        res.put("marketObservationsCount", observationsCount);
        return res;
    }

    public String generateTemplate(String templateType) {
        if ("careers".equalsIgnoreCase(templateType)) {
            return "external_source,external_id,title,category,description\n" +
                    "ONET,15-1252.00,Software Developers,Software Engineering,Develops computer applications and system programs.\n" +
                    "ONET,15-2051.00,Data Scientists,Data & Analytics,Develops analytical models and algorithms from structured data.\n";
        } else if ("market-observations".equalsIgnoreCase(templateType)) {
            return "career_id,soc_code,metric_type,value,text_value,unit,currency,geography,period_start,period_end,sample_size,coverage,methodology,confidence,is_projection\n" +
                    "software-engineer,15-1252,MEDIAN_SALARY,,FORMAT_EXAMPLE_ONLY,CURRENCY_ANNUAL,USD,US,2025-05-01,2025-05-31,,NATIONAL,BLS_OEWS_SURVEY,MEDIUM,false\n" +
                    "software-engineer,15-1252,PROJECTED_GROWTH,,FORMAT_EXAMPLE_ONLY,PERCENT,,US,2025-01-01,2035-12-31,,NATIONAL,BLS_10YR_EMPLOYMENT_PROJECTIONS,MEDIUM,true\n";
        } else if ("skills".equalsIgnoreCase(templateType)) {
            return "name,category,description\n" +
                    "Kubernetes Security,Cloud & Infrastructure,Securing container clusters and network policies.\n" +
                    "Terraform,Cloud & Infrastructure,Infrastructure as Code provisioning tool.\n";
        }
        return "id,title,description\n";
    }

    private String[] parseCsvLine(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;

        for (char c : line.toCharArray()) {
            if (c == '\"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                tokens.add(sb.toString().trim());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        tokens.add(sb.toString().trim());
        return tokens.toArray(new String[0]);
    }

    private Map<String, String> mapRow(List<String> headers, String[] parts) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < headers.size(); i++) {
            String val = (i < parts.length) ? parts[i].trim().replace("\"", "") : "";
            map.put(headers.get(i).toLowerCase().trim(), val);
        }
        return map;
    }
}
