package com.skillpilot.controller;

import com.skillpilot.dto.request.RelevantSkillsRequest;
import com.skillpilot.dto.response.RelevantSkillResponse;
import com.skillpilot.dto.response.SkillCategoryResponse;
import com.skillpilot.entity.Skill;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.SkillService;
import lombok.RequiredArgsConstructor;
import com.skillpilot.dto.response.SkillResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/skills")
@RequiredArgsConstructor
public class SkillController {

    private final SkillService skillService;

    @GetMapping
    public ResponseEntity<List<SkillResponse>> getActiveSkills() {
        List<SkillResponse> response = skillService.getActiveSkills().stream()
                .map(SkillResponse::fromEntity)
                .collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/categories")
    public ResponseEntity<List<SkillCategoryResponse>> getActiveCategories() {
        return ResponseEntity.ok(skillService.getActiveCategories());
    }

    @PostMapping("/relevant")
    public ResponseEntity<List<RelevantSkillResponse>> getRelevantSkills(
            @RequestBody(required = false) RelevantSkillsRequest request,
            @AuthenticationPrincipal SecurityUser securityUser) {
        String userId = securityUser != null ? securityUser.getId() : null;
        return ResponseEntity.ok(skillService.getRelevantSkills(request, userId));
    }

    @GetMapping("/relevant")
    public ResponseEntity<List<RelevantSkillResponse>> getRelevantSkillsForUser(
            @AuthenticationPrincipal SecurityUser securityUser) {
        String userId = securityUser != null ? securityUser.getId() : null;
        return ResponseEntity.ok(skillService.getRelevantSkills(Collections.emptyList(), userId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SkillResponse> getSkillById(@PathVariable String id) {
        return ResponseEntity.ok(SkillResponse.fromEntity(skillService.getSkillById(id)));
    }
}
