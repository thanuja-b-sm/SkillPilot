package com.skillpilot.entity.okb;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "okb_source_concept_rels", uniqueConstraints = {
    @UniqueConstraint(name = "uq_okb_ccr_unique", columnNames = {"release_id", "from_concept_id", "to_concept_id", "relation_type"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OkbSourceConceptRel {

    @Id
    @Column(length = 64)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "release_id", nullable = false)
    private OkbDatasetRelease release;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_concept_id", nullable = false)
    private OkbSourceConcept fromConcept;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_concept_id", nullable = false)
    private OkbSourceConcept toConcept;

    @Column(name = "relation_type", nullable = false, length = 64)
    private String relationType;

    @Column(name = "source_attributes_json", columnDefinition = "LONGTEXT")
    private String sourceAttributesJson;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
