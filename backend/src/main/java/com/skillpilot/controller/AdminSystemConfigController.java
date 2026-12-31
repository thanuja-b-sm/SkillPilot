package com.skillpilot.controller;

import com.skillpilot.service.SystemConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminSystemConfigController {

    private final SystemConfigService systemConfigService;
    private final com.skillpilot.service.EmailService emailService;

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        return ResponseEntity.ok(systemConfigService.getDashboardStats());
    }

    @GetMapping("/system/mail-health")
    public ResponseEntity<Map<String, Object>> getMailHealth() {
        return ResponseEntity.ok(emailService.getMailHealthDiagnostics());
    }
}

