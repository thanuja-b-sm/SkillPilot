package com.skillpilot.controller;

import com.skillpilot.dto.ai.AdminAiProviderTestResult;
import com.skillpilot.dto.ai.AdminAiProvidersOverviewResponse;
import com.skillpilot.dto.ai.AiTelemetryStatusResponse;
import com.skillpilot.dto.request.AdminAiModelRequest;
import com.skillpilot.dto.request.AdminAiProviderConfigRequest;
import com.skillpilot.dto.request.AdminAiProviderOrderRequest;
import com.skillpilot.dto.request.AdminAiToggleRequest;
import com.skillpilot.service.ai.AiOrchestratorService;
import com.skillpilot.service.ai.AiRuntimeConfigurationService;
import com.skillpilot.service.ai.provider.AiHealthReport;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/ai")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminAiController {

    private final AiOrchestratorService aiOrchestratorService;
    private final AiRuntimeConfigurationService runtimeConfigurationService;

    @GetMapping("/status")
    public ResponseEntity<AiTelemetryStatusResponse> getAiStatus() {
        return ResponseEntity.ok(aiOrchestratorService.getAdminAiStatus());
    }

    @PostMapping("/test")
    public ResponseEntity<AiHealthReport> testAiConnection() {
        return ResponseEntity.ok(aiOrchestratorService.testAdminAiConnection());
    }

    @PostMapping("/toggle")
    public ResponseEntity<Map<String, Object>> toggleAi(@RequestBody @Valid AdminAiToggleRequest request) {
        aiOrchestratorService.setAiEnabled(request.isEnabled());
        return ResponseEntity.ok(Map.of(
                "globalAiEnabled", request.isEnabled(),
                "enabled", request.isEnabled(),
                "message", request.isEnabled()
                        ? "Global AI execution enabled"
                        : "Global AI execution disabled — all LLM calls skipped; deterministic fallback active"
        ));
    }

    @PostMapping("/model")
    public ResponseEntity<Map<String, Object>> updateModel(@RequestBody @Valid AdminAiModelRequest request) {
        aiOrchestratorService.setAiModel(request.getModel());
        return ResponseEntity.ok(Map.of(
                "model", request.getModel(),
                "message", "Configured model updated to " + request.getModel()
        ));
    }

    // ==========================================
    // Phase 9.3: Multi-Provider Runtime Management
    // ==========================================

    @GetMapping("/providers")
    public ResponseEntity<AdminAiProvidersOverviewResponse> getProviders() {
        return ResponseEntity.ok(runtimeConfigurationService.getProvidersOverview());
    }

    @PostMapping("/providers/{providerId}/configure")
    public ResponseEntity<?> configureProvider(
            @PathVariable String providerId,
            @RequestBody @Valid AdminAiProviderConfigRequest request) {
        try {
            return ResponseEntity.ok(runtimeConfigurationService.configureProvider(providerId, request));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/providers/{providerId}/toggle")
    public ResponseEntity<?> toggleProvider(
            @PathVariable String providerId,
            @RequestBody @Valid AdminAiToggleRequest request) {
        try {
            return ResponseEntity.ok(runtimeConfigurationService.toggleProvider(providerId, request.isEnabled()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/providers/order")
    public ResponseEntity<?> updateProviderOrder(@RequestBody @Valid AdminAiProviderOrderRequest request) {
        try {
            return ResponseEntity.ok(runtimeConfigurationService.updateProviderOrder(request.getProviderOrder()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/providers/{providerId}/test")
    public ResponseEntity<?> testProvider(@PathVariable String providerId) {
        try {
            AdminAiProviderTestResult result = runtimeConfigurationService.testProviderConnection(providerId);
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/idle-shutdown")
    public ResponseEntity<?> configureIdleShutdown(
            @RequestBody @Valid com.skillpilot.dto.request.AdminAiIdleShutdownRequest request) {
        try {
            return ResponseEntity.ok(runtimeConfigurationService.configureIdleShutdown(
                    request.isEnabled(), request.getHours(), request.getMinutes()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
