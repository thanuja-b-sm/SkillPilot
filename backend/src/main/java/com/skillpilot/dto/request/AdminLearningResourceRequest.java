package com.skillpilot.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminLearningResourceRequest {

    private String id;

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Provider is required")
    private String provider;

    @NotBlank(message = "URL is required")
    private String url;

    @NotNull(message = "ResourceType is required")
    private String resourceType;

    private String description;
    private String difficulty; // BEGINNER, INTERMEDIATE, ADVANCED, ALL_LEVELS
    private String language;
    private Integer estimatedMinutes;
    private String accessType; // FREE, PAID, FREEMIUM, UNKNOWN
    private Boolean isFree;
    private String source;
    private String status; // ACTIVE, UNVERIFIED, UNAVAILABLE, ARCHIVED

    private List<SkillMappingItem> skillMappings;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SkillMappingItem {
        @NotBlank(message = "SkillId is required")
        private String skillId;
        private String relevance; // PRIMARY, SECONDARY, REFERENCE
        private String coverage;
    }
}
