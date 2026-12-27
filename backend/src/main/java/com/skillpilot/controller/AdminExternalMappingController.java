package com.skillpilot.controller;

import com.skillpilot.dto.request.CareerAliasRequest;
import com.skillpilot.dto.request.CareerExternalMappingRequest;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.CareerAlias;
import com.skillpilot.entity.CareerExternalMapping;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.CareerAliasRepository;
import com.skillpilot.repository.CareerExternalMappingRepository;
import com.skillpilot.repository.CareerRepository;
import jakarta.validation.Valid;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/admin/mappings")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class AdminExternalMappingController {

    private final CareerExternalMappingRepository mappingRepository;
    private final CareerAliasRepository aliasRepository;
    private final CareerRepository careerRepository;

    @Data
    @Builder
    public static class CareerExternalMappingResponse {
        private String id;
        private String careerId;
        private String careerTitle;
        private String source;
        private String externalId;
        private String sourceVersion;
        private String mappingConfidence;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    @Builder
    public static class CareerAliasResponse {
        private String id;
        private String careerId;
        private String careerTitle;
        private String aliasTitle;
        private String source;
        private LocalDateTime createdAt;
    }

    @GetMapping("/careers")
    @Transactional(readOnly = true)
    public ResponseEntity<List<CareerExternalMappingResponse>> getAllCareerMappings(
            @RequestParam(required = false) String careerId,
            @RequestParam(required = false) String source
    ) {
        List<CareerExternalMapping> list;
        if (careerId != null && !careerId.isBlank()) {
            list = mappingRepository.findByCareerId(careerId);
        } else if (source != null && !source.isBlank()) {
            list = mappingRepository.findBySource(source.toUpperCase());
        } else {
            list = mappingRepository.findAll();
        }
        return ResponseEntity.ok(list.stream().map(this::toMappingResponse).toList());
    }

    @PostMapping("/careers")
    @Transactional
    public ResponseEntity<CareerExternalMappingResponse> createOrUpdateMapping(
            @Valid @RequestBody CareerExternalMappingRequest req
    ) {
        Career career = careerRepository.findById(req.getCareerId())
                .orElseThrow(() -> new ResourceNotFoundException("Career", "id", req.getCareerId()));

        CareerExternalMapping mapping = mappingRepository
                .findByCareerIdAndSourceAndExternalId(career.getId(), req.getSource().toUpperCase(), req.getExternalId())
                .orElseGet(() -> CareerExternalMapping.builder()
                        .id(UUID.randomUUID().toString())
                        .career(career)
                        .source(req.getSource().toUpperCase())
                        .externalId(req.getExternalId())
                        .build());

        mapping.setSourceVersion(req.getSourceVersion());
        mapping.setMappingConfidence(req.getMappingConfidence() != null ? req.getMappingConfidence() : "HIGH");
        mapping = mappingRepository.save(mapping);

        return new ResponseEntity<>(toMappingResponse(mapping), HttpStatus.CREATED);
    }

    @DeleteMapping("/careers/{id}")
    @Transactional
    public ResponseEntity<Void> deleteMapping(@PathVariable String id) {
        mappingRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/aliases")
    @Transactional(readOnly = true)
    public ResponseEntity<List<CareerAliasResponse>> getCareerAliases(
            @RequestParam(required = false) String careerId
    ) {
        List<CareerAlias> list;
        if (careerId != null && !careerId.isBlank()) {
            list = aliasRepository.findByCareerId(careerId);
        } else {
            list = aliasRepository.findAll();
        }
        return ResponseEntity.ok(list.stream().map(this::toAliasResponse).toList());
    }

    @PostMapping("/aliases")
    @Transactional
    public ResponseEntity<CareerAliasResponse> createCareerAlias(
            @Valid @RequestBody CareerAliasRequest req
    ) {
        Career career = careerRepository.findById(req.getCareerId())
                .orElseThrow(() -> new ResourceNotFoundException("Career", "id", req.getCareerId()));

        CareerAlias alias = CareerAlias.builder()
                .id(UUID.randomUUID().toString())
                .career(career)
                .aliasTitle(req.getAliasTitle().trim())
                .source(req.getSource() != null ? req.getSource() : "MANUAL")
                .build();
        alias = aliasRepository.save(alias);

        return new ResponseEntity<>(toAliasResponse(alias), HttpStatus.CREATED);
    }

    @DeleteMapping("/aliases/{id}")
    @Transactional
    public ResponseEntity<Void> deleteAlias(@PathVariable String id) {
        aliasRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private CareerExternalMappingResponse toMappingResponse(CareerExternalMapping m) {
        return CareerExternalMappingResponse.builder()
                .id(m.getId())
                .careerId(m.getCareer() != null ? m.getCareer().getId() : null)
                .careerTitle(m.getCareer() != null ? m.getCareer().getTitle() : null)
                .source(m.getSource())
                .externalId(m.getExternalId())
                .sourceVersion(m.getSourceVersion())
                .mappingConfidence(m.getMappingConfidence())
                .createdAt(m.getCreatedAt())
                .updatedAt(m.getUpdatedAt())
                .build();
    }

    private CareerAliasResponse toAliasResponse(CareerAlias a) {
        return CareerAliasResponse.builder()
                .id(a.getId())
                .careerId(a.getCareer() != null ? a.getCareer().getId() : null)
                .careerTitle(a.getCareer() != null ? a.getCareer().getTitle() : null)
                .aliasTitle(a.getAliasTitle())
                .source(a.getSource())
                .createdAt(a.getCreatedAt())
                .build();
    }
}
