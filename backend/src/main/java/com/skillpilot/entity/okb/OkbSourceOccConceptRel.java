package com.skillpilot.entity.okb;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "okb_source_occ_concept_rels", uniqueConstraints = {
    @UniqueConstraint(name = "uq_okb_ocr_unique", columnNames = {"release_id", "source_occ_id", "source_concept_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OkbSourceOccConceptRel {

    @Id
    @Column(length = 64)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "release_id", nullable = false)
    private OkbDatasetRelease release;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_occ_id", nullable = false)
    private OkbSourceOccupation sourceOccupation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_concept_id", nullable = false)
    private OkbSourceConcept sourceConcept;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "relation_type", nullable = false, length = 32)
    @Builder.Default
    private OkbEnums.OccConceptRelationType relationType = OkbEnums.OccConceptRelationType.UNSPECIFIED;

    @Column(name = "onet_importance", precision = 5, scale = 2)
    private BigDecimal onetImportance;

    @Column(name = "onet_level", precision = 5, scale = 2)
    private BigDecimal onetLevel;

    @Column(name = "source_attributes_json", columnDefinition = "LONGTEXT")
    private String sourceAttributesJson;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
