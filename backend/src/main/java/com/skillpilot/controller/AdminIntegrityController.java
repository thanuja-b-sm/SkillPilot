package com.skillpilot.controller;

import com.skillpilot.service.DatasetIntegrityService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/dataset")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminIntegrityController {

    private final DatasetIntegrityService integrityService;

    @GetMapping("/integrity")
    public ResponseEntity<DatasetIntegrityService.DatasetIntegrityReport> getDatasetIntegrity() {
        return ResponseEntity.ok(integrityService.runIntegrityChecks());
    }
}
