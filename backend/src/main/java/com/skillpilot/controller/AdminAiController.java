package com.skillpilot.controller;

import com.skillpilot.dto.ai.AiTelemetryStatusResponse;
import com.skillpilot.dto.request.AdminAiModelRequest;
import com.skillpilot.dto.request.AdminAiToggleRequest;
import com.skillpilot.service.ai.AiOrchestratorService;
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
                "enabled", request.isEnabled(),
                "message", request.isEnabled() ? "AI layer enabled" : "AI layer disabled"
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
}
