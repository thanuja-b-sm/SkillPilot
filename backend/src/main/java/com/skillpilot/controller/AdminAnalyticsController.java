package com.skillpilot.controller;

import com.skillpilot.dto.analytics.*;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.AdminAuditService;
import com.skillpilot.service.analytics.ProductAnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/analytics")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Analytics", description = "Authoritative internal product analytics & behavior intelligence queries")
public class AdminAnalyticsController {

    private final ProductAnalyticsService analyticsService;
    private final AdminAuditService auditService;

    public AdminAnalyticsController(
            ProductAnalyticsService analyticsService,
            AdminAuditService auditService) {
        this.analyticsService = analyticsService;
        this.auditService = auditService;
    }

    @GetMapping("/overview")
    @Operation(summary = "Get high-level product analytics overview metrics")
    public ResponseEntity<AnalyticsOverviewResponse> getOverview(
            @RequestParam(defaultValue = "30d") String window) {
        return ResponseEntity.ok(analyticsService.getOverview(window));
    }

    @GetMapping("/funnels")
    @Operation(summary = "Get activation or discovery funnel metrics")
    public ResponseEntity<FunnelResponse> getFunnel(
            @RequestParam(required = false) String funnel,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "30d") String window) {
        String selectedFunnel = (funnel != null && !funnel.isBlank()) ? funnel : (type != null ? type : "activation");
        return ResponseEntity.ok(analyticsService.getFunnel(selectedFunnel, window));
    }

    @GetMapping("/features")
    @Operation(summary = "Get feature adoption and interaction breakdown")
    public ResponseEntity<FeatureAdoptionResponse> getFeatureAdoption(
            @RequestParam(defaultValue = "30d") String window) {
        return ResponseEntity.ok(analyticsService.getFeatureAdoption(window));
    }

    @GetMapping("/careers")
    @Operation(summary = "Get career exploration analytics (views, saves, targets)")
    public ResponseEntity<CareerAnalyticsResponse> getCareerAnalytics(
            @RequestParam(defaultValue = "30d") String window) {
        return ResponseEntity.ok(analyticsService.getCareerAnalytics(window));
    }

    @GetMapping("/roadmap")
    @Operation(summary = "Get roadmap execution and task completion metrics")
    public ResponseEntity<RoadmapAnalyticsResponse> getRoadmapAnalytics(
            @RequestParam(defaultValue = "30d") String window) {
        return ResponseEntity.ok(analyticsService.getRoadmapAnalytics(window));
    }

    @GetMapping("/resources")
    @Operation(summary = "Get learning resource engagement analytics")
    public ResponseEntity<ResourceAnalyticsResponse> getResourceAnalytics(
            @RequestParam(defaultValue = "30d") String window) {
        return ResponseEntity.ok(analyticsService.getResourceAnalytics(window));
    }

    @GetMapping("/ai")
    @Operation(summary = "Get AI product usage metrics and live vs fallback breakdown")
    public ResponseEntity<AiProductAnalyticsResponse> getAiAnalytics(
            @RequestParam(defaultValue = "30d") String window) {
        return ResponseEntity.ok(analyticsService.getAiAnalytics(window));
    }

    @GetMapping("/support")
    @Operation(summary = "Get support ticket trends and resolution metrics")
    public ResponseEntity<SupportAnalyticsResponse> getSupportAnalytics(
            @RequestParam(defaultValue = "30d") String window) {
        return ResponseEntity.ok(analyticsService.getSupportAnalytics(window));
    }

    @GetMapping("/integrity")
    @Operation(summary = "Get analytics data quality and integrity report")
    public ResponseEntity<AnalyticsIntegrityReportResponse> getIntegrityReport() {
        return ResponseEntity.ok(analyticsService.getIntegrityReport());
    }

    @GetMapping("/export")
    @Operation(summary = "Export aggregated product analytics summary CSV (Audited)")
    public ResponseEntity<String> exportSummary(
            @RequestParam(defaultValue = "30d") String window,
            @AuthenticationPrincipal SecurityUser securityUser) {

        String actorId = securityUser != null ? securityUser.getId() : "system";
        String actorEmail = securityUser != null ? securityUser.getUsername() : "admin@skillpilot.io";

        // Audit the export action
        auditService.record(
                actorId,
                actorEmail,
                "ANALYTICS_SUMMARY_EXPORTED",
                "ANALYTICS",
                window,
                "Admin exported product analytics summary for window: " + window,
                "SUCCESS",
                null,
                null
        );

        String csv = analyticsService.exportSummaryCsv(window);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"skillpilot-analytics-" + window + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }
}
