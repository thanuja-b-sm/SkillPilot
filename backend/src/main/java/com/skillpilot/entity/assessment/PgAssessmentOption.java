package com.skillpilot.entity.assessment;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "pg_assessment_options", uniqueConstraints = {
    @UniqueConstraint(name = "uq_pg_opt_item_code", columnNames = {"item_id", "option_code"})
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PgAssessmentOption {
    @Id @Column(length = 64) private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private PgAssessmentItem item;

    @Column(name = "option_code", nullable = false, length = 32) private String optionCode;
    @Column(nullable = false, length = 150) private String label;
    @Column(name = "numeric_value", nullable = false) private Integer numericValue;
    @Column(name = "dimension_weights_json", columnDefinition = "TEXT") private String dimensionWeightsJson;
    @Column(name = "display_order", nullable = false) private Integer displayOrder;
}
