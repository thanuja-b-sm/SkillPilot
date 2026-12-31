package com.skillpilot.entity.assessment;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "pg_assessment_items", uniqueConstraints = {
    @UniqueConstraint(name = "uq_pg_item_ver_code", columnNames = {"version_id", "item_code"})
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PgAssessmentItem {
    @Id @Column(length = 64) private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false)
    private PgAssessmentVersion version;

    @Column(name = "item_code", nullable = false, length = 64) private String itemCode;

    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 16)
    private AssessmentEnums.AssessmentLevel level;

    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "construct_domain", nullable = false, length = 32)
    private AssessmentEnums.ConstructDomain constructDomain;

    @Column(name = "dimension_code", nullable = false, length = 24) private String dimensionCode;
    @Column(name = "prompt_text", nullable = false, columnDefinition = "TEXT") private String promptText;

    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "response_format", nullable = false, length = 24)
    private AssessmentEnums.ResponseFormat responseFormat;

    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "scoring_direction", nullable = false, length = 16)
    @Builder.Default
    private AssessmentEnums.ScoringDirection scoringDirection = AssessmentEnums.ScoringDirection.POSITIVE;

    @Column(name = "reverse_scored", nullable = false) @Builder.Default private Boolean reverseScored = false;
    @Column(name = "display_order", nullable = false) private Integer displayOrder;
    @Column(name = "is_active", nullable = false) @Builder.Default private Boolean isActive = true;
}
