package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "skill_external_mappings", uniqueConstraints = {
    @UniqueConstraint(name = "uq_skill_source_ext", columnNames = {"skill_id", "source", "external_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SkillExternalMapping {

    @Id
    @Column(length = 36)
    private String id;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Transient
    public String getSkillId() {
        return skill != null ? skill.getId() : null;
    }

    @Transient
    public String getSkillName() {
        return skill != null ? skill.getName() : null;
    }


    @Column(nullable = false, length = 32)

    private String source; // ONET, ESCO, BLS

    @Column(name = "external_id", nullable = false, length = 150)
    private String externalId;

    @Column(name = "source_version", length = 50)
    private String sourceVersion;

    @Column(name = "mapping_confidence", nullable = false, length = 20)
    @Builder.Default
    private String mappingConfidence = "HIGH";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
