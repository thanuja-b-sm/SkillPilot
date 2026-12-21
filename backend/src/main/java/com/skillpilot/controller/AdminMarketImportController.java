package com.skillpilot.controller;

import com.skillpilot.dto.response.CsvValidationPreviewResponse;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.market.CsvImportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/market-import")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class AdminMarketImportController {

    private final CsvImportService csvImportService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CsvValidationPreviewResponse> uploadCsv(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "false") boolean apply,
            @AuthenticationPrincipal SecurityUser user
    ) {
        try {
            byte[] bytes = file.getBytes();
            ByteArrayInputStream is = new ByteArrayInputStream(bytes);
            CsvValidationPreviewResponse preview = csvImportService.validateCsvFile(
                    is, file.getOriginalFilename());
            if (apply && Boolean.TRUE.equals(preview.getValid())) {
                String adminEmail = user != null ? user.getUsername() : "admin@skillpilot.io";
                ByteArrayInputStream isApply = new ByteArrayInputStream(bytes);
                String schema = type != null ? type : preview.getDetectedSchema();
                csvImportService.applyValidatedCsv(isApply, schema, adminEmail);
            }
            return ResponseEntity.ok(preview);
        } catch (Exception e) {
            log.error("Failed to read uploaded file: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping(value = "/upload-text")
    public ResponseEntity<CsvValidationPreviewResponse> uploadCsvText(
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "false") boolean apply,
            @RequestBody String csvContent,
            @AuthenticationPrincipal SecurityUser user
    ) {
        byte[] bytes = csvContent.getBytes(StandardCharsets.UTF_8);
        ByteArrayInputStream is = new ByteArrayInputStream(bytes);
        CsvValidationPreviewResponse preview = csvImportService.validateCsvFile(is, "upload.csv");
        if (apply && Boolean.TRUE.equals(preview.getValid())) {
            String adminEmail = user != null ? user.getUsername() : "admin@skillpilot.io";
            ByteArrayInputStream isApply = new ByteArrayInputStream(bytes);
            String schema = type != null ? type : preview.getDetectedSchema();
            csvImportService.applyValidatedCsv(isApply, schema, adminEmail);
        }
        return ResponseEntity.ok(preview);
    }

    @PostMapping(value = "/apply-text")
    public ResponseEntity<Map<String, Object>> applyCsvText(
            @RequestParam String schemaType,
            @RequestBody String csvContent,
            @AuthenticationPrincipal SecurityUser user
    ) {
        String adminEmail = user != null ? user.getUsername() : "admin@skillpilot.io";
        ByteArrayInputStream is = new ByteArrayInputStream(csvContent.getBytes(StandardCharsets.UTF_8));
        Map<String, Object> result = csvImportService.applyValidatedCsv(is, schemaType, adminEmail);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/templates/{templateType}")
    public ResponseEntity<String> getCsvTemplate(@PathVariable String templateType) {
        String template = csvImportService.generateTemplate(templateType);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + templateType + "_template.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(template);
    }
}
