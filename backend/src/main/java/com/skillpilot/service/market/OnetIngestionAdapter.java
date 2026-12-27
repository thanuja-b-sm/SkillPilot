package com.skillpilot.service.market;

import com.skillpilot.dto.response.DatasetImportPreviewResponse;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Active occupation and skills taxonomy provider for O*NET.
 *
 * Acquisition model:
 * - Official downloadable O*NET release files (TSV/CSV such as "Occupation Data.txt").
 * - Optional live API connectivity probe against /about/ when ONET_API_KEY is configured.
 * - Never fabricates synthetic occupations in active import paths.
 */
@Component
@Slf4j
public class OnetIngestionAdapter implements ExternalDataProvider {

    public static final String SOURCE_NAME = "ONET";
    public static final String CURRENT_VERSION = "31.1";
    private static final Pattern SOC_CODE_PATTERN = Pattern.compile("^\\d{2}-\\d{4}\\.\\d{2}$");

    @Value("${onet.api-key:${onet.api.key:}}")
    private String onetApiKey;

    @Value("${onet.base-url:${onet.base.url:https://api-v2.onetcenter.org}}")
    private String onetBaseUrl;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Override
    public String sourceCode() {
        return SOURCE_NAME;
    }

    @Override
    public String displayName() {
        return "O*NET Occupational Information Network";
    }

    @Override
    public String acquisitionMode() {
        return "RELEASE_FILE_IMPORT_WITH_OPTIONAL_API";
    }

    @Override
    public boolean isConfigured() {
        return onetApiKey != null && !onetApiKey.isBlank();
    }

    @Override
    public List<String> supportedGeographies() {
        return List.of("US", "GLOBAL_TAXONOMY");
    }

    /**
     * Tests live connectivity against O*NET Web Services /about/ endpoint.
     * Requires X-API-Key header. Never logs or returns secret values.
     */
    public boolean testConnection() {
        if (!isConfigured()) {
            log.warn("O*NET testConnection called while ONET_API_KEY is not configured.");
            return false;
        }
        try {
            String url = onetBaseUrl.endsWith("/") ? (onetBaseUrl + "about/") : (onetBaseUrl + "/about/");
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(8))
                    .header("X-API-Key", onetApiKey)
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                log.info("O*NET Web Services connection verified (HTTP 200).");
                return true;
            }
            log.warn("O*NET live API testConnection returned HTTP {}", response.statusCode());
            return false;
        } catch (Exception e) {
            log.warn("O*NET live API testConnection failed: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public DatasetImportPreviewResponse validateAndPreview(InputStream input, String sourceVersion, boolean developmentFixture) {
        ParseResult parsed = parseReleaseStream(input, sourceVersion, developmentFixture);
        return parsed.preview();
    }

    public ParseResult parseReleaseStream(InputStream input, String sourceVersion, boolean developmentFixture) {
        List<OnetOccupationRecord> validRecords = new ArrayList<>();
        List<DatasetImportPreviewResponse.ValidationIssue> errors = new ArrayList<>();
        List<Map<String, Object>> previewRows = new ArrayList<>();
        List<String> normalizedHeaders = new ArrayList<>();
        Set<String> seenSocCodes = new HashSet<>();

        int totalRows = 0;
        int duplicateCount = 0;
        String detectedFormat = "UNKNOWN";

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null || headerLine.isBlank()) {
                errors.add(issue(0, "file", "Uploaded O*NET release file is empty.", ""));
                return buildResult(sourceVersion, developmentFixture, "EMPTY", 0, 0, 0,
                        normalizedHeaders, previewRows, errors, validRecords);
            }
            if (headerLine.startsWith("\uFEFF")) {
                headerLine = headerLine.substring(1);
            }

            char delimiter = headerLine.contains("\t") ? '\t' : ',';
            detectedFormat = delimiter == '\t' ? "ONET_TSV" : "ONET_CSV";
            String[] rawHeaders = splitDelimitedLine(headerLine, delimiter);
            for (String h : rawHeaders) {
                normalizedHeaders.add(normalizeHeader(h));
            }

            int socIdx = firstIndex(normalizedHeaders, "onet_soc_code", "soc_code", "external_id");
            int titleIdx = firstIndex(normalizedHeaders, "title", "occupation_title");
            int descIdx = firstIndex(normalizedHeaders, "description");
            int catIdx = firstIndex(normalizedHeaders, "category");
            int jobZoneIdx = firstIndex(normalizedHeaders, "job_zone");
            int altIdx = firstIndex(normalizedHeaders, "alternate_titles");
            int skillIdx = firstIndex(normalizedHeaders, "skills");

            if (socIdx < 0 || titleIdx < 0 || descIdx < 0) {
                errors.add(issue(1, "headers",
                        "Missing required O*NET columns. Expected O*NET-SOC Code (or soc_code/external_id), Title, and Description.",
                        headerLine));
                return buildResult(sourceVersion, developmentFixture, detectedFormat, 0, 0, 0,
                        normalizedHeaders, previewRows, errors, validRecords);
            }

            String line;
            int rowNum = 1;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                rowNum++;
                totalRows++;
                String[] parts = splitDelimitedLine(line, delimiter);

                String socCode = valueAt(parts, socIdx);
                String title = valueAt(parts, titleIdx);
                String description = valueAt(parts, descIdx);
                String category = catIdx >= 0 ? valueAt(parts, catIdx) : "General";
                String jobZoneRaw = jobZoneIdx >= 0 ? valueAt(parts, jobZoneIdx) : "";
                String altRaw = altIdx >= 0 ? valueAt(parts, altIdx) : "";
                String skillRaw = skillIdx >= 0 ? valueAt(parts, skillIdx) : "";

                boolean rowInvalid = false;
                if (socCode.isBlank() || !SOC_CODE_PATTERN.matcher(socCode).matches()) {
                    errors.add(issue(rowNum, "soc_code", "Invalid O*NET-SOC code format (expected NN-NNNN.NN).", socCode));
                    rowInvalid = true;
                } else if (!seenSocCodes.add(socCode)) {
                    duplicateCount++;
                    errors.add(issue(rowNum, "soc_code", "Duplicate O*NET-SOC code in release file.", socCode));
                    rowInvalid = true;
                }

                if (title.isBlank()) {
                    errors.add(issue(rowNum, "title", "Occupation title is required.", title));
                    rowInvalid = true;
                }
                if (description.isBlank()) {
                    errors.add(issue(rowNum, "description", "Occupation description is required.", description));
                    rowInvalid = true;
                }

                Integer jobZone = null;
                if (!jobZoneRaw.isBlank()) {
                    try {
                        int parsedZone = Integer.parseInt(jobZoneRaw);
                        if (parsedZone < 1 || parsedZone > 5) {
                            errors.add(issue(rowNum, "job_zone", "Job Zone must be between 1 and 5.", jobZoneRaw));
                            rowInvalid = true;
                        } else {
                            jobZone = parsedZone;
                        }
                    } catch (NumberFormatException nfe) {
                        errors.add(issue(rowNum, "job_zone", "Job Zone must be an integer between 1 and 5.", jobZoneRaw));
                        rowInvalid = true;
                    }
                }

                List<String> altTitles = parseSemicolonList(altRaw);
                List<OnetSkillRequirement> skills = parseSkillList(skillRaw);

                if (previewRows.size() < 20) {
                    Map<String, Object> preview = new LinkedHashMap<>();
                    preview.put("soc_code", socCode);
                    preview.put("title", title);
                    preview.put("category", category.isBlank() ? "General" : category);
                    preview.put("job_zone", jobZone);
                    preview.put("skill_count", skills.size());
                    preview.put("status", rowInvalid ? "REJECTED" : "VALID");
                    previewRows.add(preview);
                }

                if (!rowInvalid) {
                    validRecords.add(OnetOccupationRecord.builder()
                            .socCode(socCode)
                            .title(title)
                            .description(description)
                            .category(category.isBlank() ? "General" : category)
                            .jobZone(jobZone)
                            .alternateTitles(altTitles)
                            .skills(skills)
                            .build());
                }
            }
        } catch (Exception e) {
            log.error("Failed to parse O*NET release file: {}", e.getMessage());
            errors.add(issue(0, "parse", "Failed to parse O*NET release file: " + e.getMessage(), ""));
        }

        return buildResult(sourceVersion, developmentFixture, detectedFormat, totalRows, duplicateCount,
                errors.size(), normalizedHeaders, previewRows, errors, validRecords);
    }

    private ParseResult buildResult(String sourceVersion, boolean developmentFixture, String format,
                                    int totalRows, int duplicateCount, int errorCount,
                                    List<String> headers, List<Map<String, Object>> previewRows,
                                    List<DatasetImportPreviewResponse.ValidationIssue> errors,
                                    List<OnetOccupationRecord> validRecords) {
        String effectiveVersion = (sourceVersion != null && !sourceVersion.isBlank()) ? sourceVersion : CURRENT_VERSION;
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

    private List<String> parseSemicolonList(String raw) {
        if (raw == null || raw.isBlank()) return Collections.emptyList();
        return Arrays.stream(raw.split(";"))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .distinct()
                .toList();
    }

    private List<OnetSkillRequirement> parseSkillList(String raw) {
        if (raw == null || raw.isBlank()) return Collections.emptyList();
        List<OnetSkillRequirement> skills = new ArrayList<>();
        for (String token : raw.split(";")) {
            String trimmed = token.trim();
            if (trimmed.isBlank()) continue;
            String[] pair = trimmed.split(":");
            String name = pair[0].trim();
            int level = 3;
            boolean essential = true;
            if (pair.length >= 2) {
                try { level = Math.max(1, Math.min(5, Integer.parseInt(pair[1].trim()))); } catch (NumberFormatException ignored) {}
            }
            if (pair.length >= 3) {
                essential = !"optional".equalsIgnoreCase(pair[2].trim()) && !"false".equalsIgnoreCase(pair[2].trim());
            }
            skills.add(OnetSkillRequirement.builder()
                    .externalSkillId("ONET-" + name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "-"))
                    .skillName(name)
                    .requiredLevel(level)
                    .isEssential(essential)
                    .build());
        }
        return skills;
    }

    private static String normalizeHeader(String header) {
        return header.trim().replace("\"", "").toLowerCase(Locale.ROOT)
                .replace("*", "")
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

    public record ParseResult(DatasetImportPreviewResponse preview, List<OnetOccupationRecord> records) {}

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class OnetOccupationRecord {
        private String socCode;
        private String title;
        private String description;
        private String category;
        private Integer jobZone;
        private List<String> alternateTitles;
        private List<OnetSkillRequirement> skills;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class OnetSkillRequirement {
        private String externalSkillId;
        private String skillName;
        private Integer requiredLevel;
        private Boolean isEssential;
    }
}
