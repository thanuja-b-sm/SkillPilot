package com.skillpilot.controller;

import com.skillpilot.dto.response.CareerCategoryResponse;
import com.skillpilot.dto.response.CareerResponse;
import com.skillpilot.service.CareerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/careers")
@RequiredArgsConstructor
public class CareerController {

    private final CareerService careerService;

    @GetMapping
    public ResponseEntity<List<CareerResponse>> getActiveCareers(
            @RequestParam(required = false) List<String> categories) {
        if (categories != null && !categories.isEmpty()) {
            return ResponseEntity.ok(careerService.getActiveCareersByCategories(categories));
        }
        return ResponseEntity.ok(careerService.getActiveCareers());
    }

    @GetMapping("/categories")
    public ResponseEntity<List<CareerCategoryResponse>> getActiveCategories() {
        return ResponseEntity.ok(careerService.getActiveCategories());
    }

    @GetMapping("/{id}")
    public ResponseEntity<CareerResponse> getCareerById(@PathVariable String id) {
        return ResponseEntity.ok(careerService.getCareerById(id));
    }

    @GetMapping("/{id}/skills")
    public ResponseEntity<List<com.skillpilot.dto.response.CareerRequirementResponse>> getSkillsForCareer(@PathVariable String id) {
        return ResponseEntity.ok(careerService.getSkillsForCareer(id));
    }
}
