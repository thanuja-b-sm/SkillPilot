package com.skillpilot.controller;

import com.skillpilot.dto.analytics.BatchIngestEventsRequest;
import com.skillpilot.dto.analytics.ProductEventDto;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.analytics.ProductAnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/analytics")
@Tag(name = "Analytics Ingestion", description = "Public & authenticated frontend product behavioral event ingestion")
public class AnalyticsIngestionController {

    private final ProductAnalyticsService analyticsService;

    public AnalyticsIngestionController(ProductAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @PostMapping("/events")
    @Operation(summary = "Batch ingest client-side product behavioral events")
    public ResponseEntity<Map<String, Object>> ingestEvents(
            @RequestBody(required = false) BatchIngestEventsRequest request,
            @AuthenticationPrincipal SecurityUser securityUser) {

        String authUserId = securityUser != null ? securityUser.getId() : null;
        List<ProductEventDto> events = (request != null && request.getEvents() != null)
                ? request.getEvents()
                : Collections.emptyList();

        int processed = analyticsService.ingestFrontendEvents(events, authUserId);

        return ResponseEntity.ok(Map.of(
                "status", "SUCCESS",
                "received", events.size(),
                "ingested", processed,
                "ingestedCount", processed
        ));
    }
}
