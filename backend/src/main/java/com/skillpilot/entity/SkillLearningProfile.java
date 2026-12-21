package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "skill_learning_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SkillLearningProfile {

    @Id
    @Column(length = 36)
    private String id;

    @OneToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "skill_id", nullable = false, unique = true)
    private Skill skill;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String difficulty = "INTERMEDIATE"; // BEGINNER, INTERMEDIATE, ADVANCED

    @Column(name = "estimated_hours_per_level", nullable = false)
    @Builder.Default
    private Integer estimatedHoursPerLevel = 12;

    @Column(name = "validation_hours", nullable = false)
    @Builder.Default
    private Integer validationHours = 4;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;
}
