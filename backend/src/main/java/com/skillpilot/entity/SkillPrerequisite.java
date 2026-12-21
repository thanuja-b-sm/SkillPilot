package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "skill_prerequisites", uniqueConstraints = {
    @UniqueConstraint(name = "uq_skill_prerequisite", columnNames = {"skill_id", "prerequisite_skill_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SkillPrerequisite {

    @Id
    @Column(length = 36)
    private String id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "prerequisite_skill_id", nullable = false)
    private Skill prerequisiteSkill;

    @Column(name = "priority_order", nullable = false)
    @Builder.Default
    private Integer priorityOrder = 1;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;
}
