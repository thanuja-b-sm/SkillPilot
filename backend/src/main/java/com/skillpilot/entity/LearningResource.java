package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "learning_resources")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LearningResource {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 100)
    private String provider;

    @Column(nullable = false, unique = true, length = 500)
    private String url;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "resource_type", nullable = false, length = 30)
    private LearningResourceType resourceType;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private LearningResourceDifficulty difficulty = LearningResourceDifficulty.ALL_LEVELS;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String language = "en";

    @Column(name = "estimated_minutes")
    private Integer estimatedMinutes;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "access_type", nullable = false, length = 20)
    @Builder.Default
    private LearningResourceAccessType accessType = LearningResourceAccessType.FREE;

    @Column(name = "is_free")
    private Boolean isFree;

    @Column(nullable = false, length = 50)
    @Builder.Default
    private String source = "CURATED";

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private LearningResourceStatus status = LearningResourceStatus.ACTIVE;

    @Column(name = "last_verified_at")
    private LocalDateTime lastVerifiedAt;

    @Column(name = "verification_status", nullable = false, length = 32)
    @Builder.Default
    private String verificationStatus = "UNVERIFIED"; // UNVERIFIED, VERIFIED, UNAVAILABLE, CHECK_FAILED, REDIRECTED, MANUAL_REVIEW_REQUIRED

    @Column(name = "verification_method", nullable = false, length = 32)
    @Builder.Default
    private String verificationMethod = "NONE"; // NONE, HTTP_HEAD, HTTP_GET_BOUNDED, MANUAL_REVIEW

    @Column(name = "last_verification_attempt_at")
    private LocalDateTime lastVerificationAttemptAt;

    @Column(name = "last_http_status")
    private Integer lastHttpStatus;

    @Column(name = "final_canonical_url", length = 500)
    private String finalCanonicalUrl;

    @Column(name = "verification_failure_reason", length = 500)
    private String verificationFailureReason;

    @Column(name = "verifier_version", length = 32)
    private String verifierVersion;

    @Column(name = "source_authority", nullable = false, length = 40)
    @Builder.Default
    private String sourceAuthority = "CURATED_REFERENCE"; // OFFICIAL_DOCUMENTATION, UNIVERSITY_OR_EDUCATIONAL, REPUTABLE_TRAINING_PROVIDER, COMMUNITY_RESOURCE, CURATED_REFERENCE, UNKNOWN

    @OneToMany(mappedBy = "resource", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<LearningResourceSkill> resourceSkills = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
