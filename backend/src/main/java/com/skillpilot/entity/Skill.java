package com.skillpilot.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "skills")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class Skill {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private SkillCategory skillCategory;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @OneToMany(mappedBy = "skill", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private java.util.List<SkillExternalMapping> externalMappings = new java.util.ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public String getCategory() {
        return skillCategory != null ? skillCategory.getName() : null;
    }

    public String getCategoryName() {
        return skillCategory != null ? skillCategory.getName() : null;
    }

    public String getCategoryId() {
        return skillCategory != null ? skillCategory.getId() : null;
    }

    public void setCategory(SkillCategory category) {
        this.skillCategory = category;
    }

    public static class SkillBuilder {
        private SkillCategory skillCategory;

        public SkillBuilder category(SkillCategory skillCategory) {
            this.skillCategory = skillCategory;
            return this;
        }

        public SkillBuilder category(String categoryName) {
            if (categoryName != null) {
                this.skillCategory = SkillCategory.builder()
                        .id("cat-" + categoryName.toLowerCase().replaceAll("[^a-z0-9]+", "-"))
                        .name(categoryName)
                        .build();
            }
            return this;
        }
    }
}
