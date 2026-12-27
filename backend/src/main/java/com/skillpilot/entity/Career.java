package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "careers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Career {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, unique = true, length = 150)
    private String title;

    @Column(nullable = false, length = 100)
    private String category;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String description;


    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "career_typical_roles", joinColumns = @JoinColumn(name = "career_id"))
    @Column(name = "role_name", nullable = false, length = 150)
    @Builder.Default
    private List<String> typicalRoles = new ArrayList<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "career_prerequisites", joinColumns = @JoinColumn(name = "career_id"))
    @Column(name = "prerequisite", nullable = false, length = 200)
    @Builder.Default
    private List<String> recommendedPrerequisites = new ArrayList<>();

    @OneToMany(mappedBy = "career", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<CareerSkillRequirement> requiredSkills = new ArrayList<>();

    @OneToMany(mappedBy = "career", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<CareerExternalMapping> externalMappings = new ArrayList<>();

    @OneToMany(mappedBy = "career", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<CareerAlias> aliases = new ArrayList<>();

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "demo_scope", nullable = false, length = 32)
    @Builder.Default
    private String demoScope = "SECONDARY"; // PRIMARY_DEMO, RETAINED_OUT_OF_SCOPE, SECONDARY

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
