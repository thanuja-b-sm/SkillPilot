package com.skillpilot.entity.okb;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "okb_source_concepts", uniqueConstraints = {
    @UniqueConstraint(name = "uq_okb_scon_release_ext", columnNames = {"release_id", "external_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OkbSourceConcept {

    @Id
    @Column(length = 64)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "release_id", nullable = false)
    private OkbDatasetRelease release;

    @Column(name = "external_id", nullable = false, length = 255)
    private String externalId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "canonical_raw_id", nullable = false)
    private OkbRawSourceRecord canonicalRawRecord;

    @Column(name = "preferred_label", nullable = false, length = 500)
    private String preferredLabel;

    @Column(name = "alt_labels_json", columnDefinition = "LONGTEXT")
    private String altLabelsJson;

    @Column(columnDefinition = "LONGTEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "concept_kind", nullable = false, length = 32)
    @Builder.Default
    private OkbEnums.ConceptKind conceptKind = OkbEnums.ConceptKind.UNSPECIFIED;

    @Column(name = "source_concept_type", length = 128)
    private String sourceConceptType;

    @Column(name = "reuse_level", length = 64)
    private String reuseLevel;

    @Column(name = "source_status", length = 64)
    private String sourceStatus;

    @Column(name = "is_digital_skill", nullable = false)
    @Builder.Default
    private Boolean isDigitalSkill = false;

    @Column(name = "source_modified_at", length = 64)
    private String sourceModifiedAt;

    @Column(name = "source_attributes_json", columnDefinition = "LONGTEXT")
    private String sourceAttributesJson;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
