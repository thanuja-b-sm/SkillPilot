package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LearningResourceResponse {
    private String id;
    private String title;
    private String provider;
    private String url;
    private String resourceType;
    private String description;
    private String difficulty;
    private String language;
    private Integer estimatedMinutes;
    private String accessType;
    private Boolean isFree;
    private String source;
    private String status;
    private LocalDateTime lastVerifiedAt;
    private String verificationStatus;
    private String verificationMethod;
    private LocalDateTime lastVerificationAttemptAt;
    private Integer lastHttpStatus;
    private String finalCanonicalUrl;
    private String verificationFailureReason;
    private String verifierVersion;
    private String sourceAuthority;

    // Contextual recommendation fields
    private String relevance; // PRIMARY, SECONDARY, REFERENCE
    private String coverage;
    private String whyRecommended;
    private Double matchScore;

    // User interaction signals
    private Boolean isSaved;
    private Boolean isOpened;
    private String userFeedback;

    private List<String> mappedSkillIds;
}
