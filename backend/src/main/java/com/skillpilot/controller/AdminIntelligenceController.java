package com.skillpilot.controller;

import com.skillpilot.dto.request.CareerEducationRequest;
import com.skillpilot.dto.request.CareerOrientationRequest;
import com.skillpilot.dto.request.CareerTransferableRoleRequest;
import com.skillpilot.dto.request.SkillPrerequisiteRequest;
import com.skillpilot.dto.response.CareerEducationResponse;
import com.skillpilot.dto.response.CareerOrientationResponse;
import com.skillpilot.dto.response.CareerTransferableRoleResponse;
import com.skillpilot.dto.response.SkillPrerequisiteResponse;
import com.skillpilot.entity.*;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.*;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.AdminAuditService;
import com.skillpilot.service.SkillDependencyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Transactional
public class AdminIntelligenceController {

    private final SkillPrerequisiteRepository prerequisiteRepository;
    private final SkillRepository skillRepository;
    private final CareerRepository careerRepository;
    private final CareerOrientationProfileRepository orientationRepository;
    private final CareerEducationProfileRepository educationRepository;
    private final CareerTransferableRoleRepository transferableRoleRepository;
    private final SkillDependencyService skillDependencyService;
    private final AdminAuditService auditService;

    // --- SKILL PREREQUISITES ---
    @GetMapping("/skills/{skillId}/prerequisites")
    public ResponseEntity<List<SkillPrerequisiteResponse>> getSkillPrerequisites(@PathVariable String skillId) {
        List<SkillPrerequisite> list = prerequisiteRepository.findBySkillIdAndIsActiveTrueOrderByPriorityOrderAsc(skillId);
        return ResponseEntity.ok(list.stream().map(this::toPrereqResponse).toList());
    }

    @PostMapping("/skills/{skillId}/prerequisites")
    public ResponseEntity<SkillPrerequisiteResponse> addPrerequisite(
            @PathVariable String skillId,
            @Valid @RequestBody SkillPrerequisiteRequest req,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        SkillPrerequisite entity = skillDependencyService.addPrerequisite(
                skillId,
                req.getPrerequisiteSkillId(),
                req.getPriorityOrder(),
                user != null ? user.getUser() : null,
                request.getRemoteAddr()
        );
        return new ResponseEntity<>(toPrereqResponse(entity), HttpStatus.CREATED);
    }

    @DeleteMapping("/skills/{skillId}/prerequisites/{prerequisiteSkillId}")
    public ResponseEntity<Void> removePrerequisite(
            @PathVariable String skillId,
            @PathVariable String prerequisiteSkillId,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        skillDependencyService.removePrerequisite(
                skillId,
                prerequisiteSkillId,
                user != null ? user.getUser() : null,
                request.getRemoteAddr()
        );
        return ResponseEntity.noContent().build();
    }

    // --- CAREER ORIENTATION PROFILES ---
    @GetMapping("/careers/{careerId}/orientation")
    public ResponseEntity<List<CareerOrientationResponse>> getCareerOrientation(@PathVariable String careerId) {
        List<CareerOrientationProfile> list = orientationRepository.findByCareerId(careerId);
        return ResponseEntity.ok(list.stream().map(this::toOrientationResponse).toList());
    }

    @PostMapping("/careers/{careerId}/orientation")
    public ResponseEntity<CareerOrientationResponse> addCareerOrientation(
            @PathVariable String careerId,
            @Valid @RequestBody CareerOrientationRequest req,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        Career career = careerRepository.findById(careerId)
                .orElseThrow(() -> new ResourceNotFoundException("Career not found: " + careerId));

        WorkOrientationDimension dim;
        try {
            dim = WorkOrientationDimension.valueOf(req.getDimension().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid orientation dimension: " + req.getDimension());
        }

        CareerOrientationProfile profile = CareerOrientationProfile.builder()
                .id(UUID.randomUUID().toString())
                .career(career)
                .dimension(dim.name())
                .expectedScore(req.getExpectedLevel() != null ? req.getExpectedLevel().doubleValue() : 3.0)
                .importanceWeight(req.getImportanceWeight() != null ? req.getImportanceWeight().doubleValue() : 1.0)
                .createdAt(LocalDateTime.now())
                .build();

        CareerOrientationProfile saved = orientationRepository.save(profile);

        auditService.record(
                user != null ? user.getId() : "system",
                user != null ? user.getUsername() : "admin",
                "CAREER_ORIENTATION_ADD",
                "CAREER_ORIENTATION",
                saved.getId(),
                "None",
                String.format("Career: %s, Dimension: %s, Level: %d", career.getTitle(), dim.name(), req.getExpectedLevel()),
                "SUCCESS",
                request.getRemoteAddr()
        );

        return new ResponseEntity<>(toOrientationResponse(saved), HttpStatus.CREATED);
    }

    @DeleteMapping("/careers/orientation/{id}")
    public ResponseEntity<Void> deleteCareerOrientation(
            @PathVariable String id,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        CareerOrientationProfile profile = orientationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Orientation profile not found: " + id));

        orientationRepository.delete(profile);

        auditService.record(
                user != null ? user.getId() : "system",
                user != null ? user.getUsername() : "admin",
                "CAREER_ORIENTATION_DELETE",
                "CAREER_ORIENTATION",
                id,
                String.format("Career: %s, Dimension: %s", profile.getCareer().getTitle(), profile.getDimension()),
                "Deleted",
                "SUCCESS",
                request.getRemoteAddr()
        );

        return ResponseEntity.noContent().build();
    }

    // --- CAREER EDUCATION PROFILES ---
    @GetMapping("/careers/{careerId}/education")
    public ResponseEntity<List<CareerEducationResponse>> getCareerEducation(@PathVariable String careerId) {
        List<CareerEducationProfile> list = educationRepository.findByCareerId(careerId);
        return ResponseEntity.ok(list.stream().map(this::toEducationResponse).toList());
    }

    @PostMapping("/careers/{careerId}/education")
    public ResponseEntity<CareerEducationResponse> addCareerEducation(
            @PathVariable String careerId,
            @Valid @RequestBody CareerEducationRequest req,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        Career career = careerRepository.findById(careerId)
                .orElseThrow(() -> new ResourceNotFoundException("Career not found: " + careerId));

        CareerEducationProfile profile = CareerEducationProfile.builder()
                .id(UUID.randomUUID().toString())
                .career(career)
                .fieldOfStudy(req.getFieldOfStudy().trim())
                .relevanceTier(req.getRelevanceTier().toUpperCase().trim())
                .relevanceScore(req.getRelevanceScore() != null ? req.getRelevanceScore() : 1.0)
                .createdAt(LocalDateTime.now())
                .build();

        CareerEducationProfile saved = educationRepository.save(profile);

        auditService.record(
                user != null ? user.getId() : "system",
                user != null ? user.getUsername() : "admin",
                "CAREER_EDUCATION_ADD",
                "CAREER_EDUCATION",
                saved.getId(),
                "None",
                String.format("Career: %s, Field: %s, Tier: %s", career.getTitle(), req.getFieldOfStudy(), req.getRelevanceTier()),
                "SUCCESS",
                request.getRemoteAddr()
        );

        return new ResponseEntity<>(toEducationResponse(saved), HttpStatus.CREATED);
    }

    @DeleteMapping("/careers/education/{id}")
    public ResponseEntity<Void> deleteCareerEducation(
            @PathVariable String id,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        CareerEducationProfile profile = educationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Education profile not found: " + id));

        educationRepository.delete(profile);

        auditService.record(
                user != null ? user.getId() : "system",
                user != null ? user.getUsername() : "admin",
                "CAREER_EDUCATION_DELETE",
                "CAREER_EDUCATION",
                id,
                String.format("Career: %s, Field: %s", profile.getCareer().getTitle(), profile.getFieldOfStudy()),
                "Deleted",
                "SUCCESS",
                request.getRemoteAddr()
        );

        return ResponseEntity.noContent().build();
    }

    // --- CAREER TRANSFERABLE ROLES ---
    @GetMapping("/careers/{careerId}/transferable-roles")
    public ResponseEntity<List<CareerTransferableRoleResponse>> getCareerTransferableRoles(@PathVariable String careerId) {
        List<CareerTransferableRole> list = transferableRoleRepository.findByCareerId(careerId);
        return ResponseEntity.ok(list.stream().map(this::toTransferableRoleResponse).toList());
    }

    @PostMapping("/careers/{careerId}/transferable-roles")
    public ResponseEntity<CareerTransferableRoleResponse> addCareerTransferableRole(
            @PathVariable String careerId,
            @Valid @RequestBody CareerTransferableRoleRequest req,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        Career career = careerRepository.findById(careerId)
                .orElseThrow(() -> new ResourceNotFoundException("Career not found: " + careerId));

        CareerTransferableRole role = CareerTransferableRole.builder()
                .id(UUID.randomUUID().toString())
                .career(career)
                .roleTitle(req.getSourceRole().trim())
                .relevanceScore(req.getTransferCoefficient() != null ? req.getTransferCoefficient().doubleValue() : 1.0)
                .transferRationale(req.getRationale())
                .createdAt(LocalDateTime.now())
                .build();

        CareerTransferableRole saved = transferableRoleRepository.save(role);

        auditService.record(
                user != null ? user.getId() : "system",
                user != null ? user.getUsername() : "admin",
                "CAREER_TRANSFERABLE_ROLE_ADD",
                "CAREER_TRANSFERABLE_ROLE",
                saved.getId(),
                "None",
                String.format("Career: %s, Source: %s, Coeff: %s", career.getTitle(), req.getSourceRole(), req.getTransferCoefficient()),
                "SUCCESS",
                request.getRemoteAddr()
        );

        return new ResponseEntity<>(toTransferableRoleResponse(saved), HttpStatus.CREATED);
    }

    @DeleteMapping("/careers/transferable-roles/{id}")
    public ResponseEntity<Void> deleteCareerTransferableRole(
            @PathVariable String id,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        CareerTransferableRole role = transferableRoleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transferable role not found: " + id));

        transferableRoleRepository.delete(role);

        auditService.record(
                user != null ? user.getId() : "system",
                user != null ? user.getUsername() : "admin",
                "CAREER_TRANSFERABLE_ROLE_DELETE",
                "CAREER_TRANSFERABLE_ROLE",
                id,
                String.format("Career: %s, Source: %s", role.getCareer().getTitle(), role.getRoleTitle()),
                "Deleted",
                "SUCCESS",
                request.getRemoteAddr()
        );

        return ResponseEntity.noContent().build();
    }

    // --- MAPPERS ---
    private SkillPrerequisiteResponse toPrereqResponse(SkillPrerequisite p) {
        return SkillPrerequisiteResponse.builder()
                .id(p.getId())
                .skillId(p.getSkill().getId())
                .skillName(p.getSkill().getName())
                .prerequisiteSkillId(p.getPrerequisiteSkill().getId())
                .prerequisiteSkillName(p.getPrerequisiteSkill().getName())
                .priorityOrder(p.getPriorityOrder())
                .isActive(p.getIsActive())
                .build();
    }

    private CareerOrientationResponse toOrientationResponse(CareerOrientationProfile o) {
        return CareerOrientationResponse.builder()
                .id(o.getId())
                .careerId(o.getCareer().getId())
                .careerTitle(o.getCareer().getTitle())
                .dimension(o.getDimension())
                .expectedLevel(o.getExpectedScore() != null ? o.getExpectedScore().intValue() : 3)
                .importanceWeight(o.getImportanceWeight() != null ? o.getImportanceWeight().intValue() : 1)
                .createdAt(o.getCreatedAt())
                .build();
    }

    private CareerEducationResponse toEducationResponse(CareerEducationProfile e) {
        return CareerEducationResponse.builder()
                .id(e.getId())
                .careerId(e.getCareer().getId())
                .careerTitle(e.getCareer().getTitle())
                .fieldOfStudy(e.getFieldOfStudy())
                .relevanceTier(e.getRelevanceTier())
                .relevanceScore(e.getRelevanceScore() != null ? e.getRelevanceScore() : 1.0)
                .createdAt(e.getCreatedAt())
                .build();
    }

    private CareerTransferableRoleResponse toTransferableRoleResponse(CareerTransferableRole t) {
        return CareerTransferableRoleResponse.builder()
                .id(t.getId())
                .careerId(t.getCareer().getId())
                .careerTitle(t.getCareer().getTitle())
                .sourceRole(t.getRoleTitle())
                .transferCoefficient(t.getRelevanceScore() != null ? java.math.BigDecimal.valueOf(t.getRelevanceScore()) : java.math.BigDecimal.ONE)
                .rationale(t.getTransferRationale())
                .createdAt(t.getCreatedAt())
                .build();
    }
}
