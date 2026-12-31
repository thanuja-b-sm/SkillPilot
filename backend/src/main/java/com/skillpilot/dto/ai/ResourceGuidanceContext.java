package com.skillpilot.dto.ai;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class ResourceGuidanceContext {
    private final String targetCareerTitle;
    private final String skillOrTaskTitle;
    private final List<ResourceItem> availableResources;

    @Getter
    @Builder
    public static class ResourceItem {
        private final String resourceId;
        private final String title;
        private final String provider;
        private final String url;
        private final String type;
        private final String costTier;
        private final Integer durationHours;
        private final String difficultyLevel;
        private final String verificationStatus;
        private final String sourceAuthority;
    }
}
