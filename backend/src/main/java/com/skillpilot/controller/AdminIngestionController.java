package com.skillpilot.controller;

import com.skillpilot.dto.request.BulkApproveRequest;
import com.skillpilot.dto.request.PublishStagedCareersRequest;
import com.skillpilot.dto.request.StagedReviewActionRequest;
import com.skillpilot.dto.response.DataIngestionRunResponse;
import com.skillpilot.dto.response.MarketSourceHealthResponse;
import com.skillpilot.dto.response.StagedCareerResponse;
import com.skillpilot.entity.DataIngestionRun;
import com.skillpilot.repository.DataIngestionRunRepository;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.market.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/ingestion")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class AdminIngestionController {

    private final CareerIngestionPipelineService pipelineService;
    private final CareerStagingReviewService stagingReviewService;
    private final CareerMarketPublishingService publishingService;
    private final MarketSourceHealthService healthService;
    private final DataIngestionRunRepository runRepository;

    @GetMapping("/runs")
    public ResponseEntity<Page<DataIngestionRunResponse>> getIngestionRuns(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(runRepository.findByOrderByStartedAtDesc(pageable).map(this::toRunResponse));
    }

    @PostMapping({"/trigger", "/runs/trigger", "/runs/trigger/{source}"})
    public ResponseEntity<DataIngestionRunResponse> triggerIngestionRun(
            @PathVariable(required = false) String source,
            @RequestParam(name = "source", required = false) String querySource,
            @AuthenticationPrincipal SecurityUser user
    ) {
        String effectiveSource = source != null && !source.isBlank() ? source : (querySource != null ? querySource : "ONET");
        String adminEmail = user != null ? user.getUsername() : "admin@skillpilot.io";
        DataIngestionRun run;
        if ("ESCO".equalsIgnoreCase(effectiveSource)) {
            run = pipelineService.runEscoIngestion("MANUAL", adminEmail);
        } else {
            run = pipelineService.runOnetIngestion("MANUAL", adminEmail);
        }
        return new ResponseEntity<>(toRunResponse(run), HttpStatus.CREATED);
    }

    @GetMapping("/staged")
    public ResponseEntity<Page<StagedCareerResponse>> getStagedRecords(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String source,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(stagingReviewService.getStagedRecords(status, pageable));
    }

    @GetMapping("/staged/{id}")
    public ResponseEntity<StagedCareerResponse> getStagedRecord(@PathVariable String id) {
        return ResponseEntity.ok(stagingReviewService.getStagedRecord(id));
    }

    @RequestMapping(value = "/staged/{id}/review", method = {RequestMethod.PUT, RequestMethod.POST})
    public ResponseEntity<StagedCareerResponse> reviewStagedRecord(
            @PathVariable String id,
            @Valid @RequestBody StagedReviewActionRequest req,
            @AuthenticationPrincipal SecurityUser user
    ) {
        String adminEmail = user != null ? user.getUsername() : "admin@skillpilot.io";
        return ResponseEntity.ok(stagingReviewService.reviewRecord(id, req, adminEmail));
    }

    @PostMapping("/staged/bulk-approve")
    public ResponseEntity<Map<String, Object>> bulkApproveStagedRecords(
            @RequestBody(required = false) BulkApproveRequest req,
            @AuthenticationPrincipal SecurityUser user
    ) {
        if (req == null) {
            req = new BulkApproveRequest();
        }
        String adminEmail = user != null ? user.getUsername() : "admin@skillpilot.io";
        int count = stagingReviewService.bulkApprove(req, adminEmail);
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "approvedCount", count, "message", "Bulk approved " + count + " records"));
    }

    @PostMapping({"/publish", "/staged/publish"})
    public ResponseEntity<Map<String, Object>> publishApprovedRecords(
            @RequestBody(required = false) PublishStagedCareersRequest req,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        if (req == null) {
            req = new PublishStagedCareersRequest();
        }
        String adminId = user != null ? user.getId() : "admin";
        String adminEmail = user != null ? user.getUsername() : "admin@skillpilot.io";
        Map<String, Object> result = publishingService.publishApprovedRecords(
                req, adminId, adminEmail, request.getRemoteAddr());
        return ResponseEntity.ok(result);
    }


    @GetMapping("/sources")
    public ResponseEntity<List<MarketSourceHealthResponse>> getSourceHealth() {
        return ResponseEntity.ok(healthService.getAllSourceHealth());
    }

    @PostMapping("/sources/{source}/test")
    public ResponseEntity<MarketSourceHealthResponse> testSourceConnection(@PathVariable String source) {
        MarketSourceHealthResponse result = healthService.testSourceConnection(source);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/sources/{source}/refresh")
    public ResponseEntity<MarketSourceHealthResponse> refreshSource(@PathVariable String source) {
        healthService.testSourceConnection(source);
        return ResponseEntity.ok(healthService.getSourceHealth(source));
    }

    private DataIngestionRunResponse toRunResponse(DataIngestionRun run) {
        return DataIngestionRunResponse.builder()
                .id(run.getId())
                .source(run.getSource())
                .sourceVersion(run.getSourceVersion())
                .triggerType(run.getTriggerType())
                .startedAt(run.getStartedAt())
                .completedAt(run.getCompletedAt())
                .status(run.getStatus())
                .recordCount(run.getRecordCount())
                .newCount(run.getNewCount())
                .updatedCount(run.getUpdatedCount())
                .unchangedCount(run.getUnchangedCount())
                .rejectedCount(run.getRejectedCount())
                .reviewCount(run.getReviewCount())
                .publishedCount(run.getPublishedCount())
                .errorCount(run.getErrorCount())
                .checksum(run.getChecksum())
                .errorLog(run.getErrorLog())
                .createdBy(run.getCreatedBy())
                .build();
    }
}
