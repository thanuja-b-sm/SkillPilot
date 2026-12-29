package com.skillpilot.entity.assessment;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "pg_adaptive_rules", uniqueConstraints = {
    @UniqueConstraint(name = "uq_pg_rule_ver_code", columnNames = {"version_id", "rule_code"})
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PgAdaptiveRule {
    @Id @Column(length = 64) private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false)
    private PgAssessmentVersion version;

    @Column(name = "rule_code", nullable = false, length = 64) private String ruleCode;
    @Column(nullable = false) private Integer priority;

    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "trigger_type", nullable = false, length = 32)
    private AssessmentEnums.TriggerType triggerType;

    @Column(name = "condition_json", nullable = false, columnDefinition = "TEXT") private String conditionJson;
    @Column(nullable = false, columnDefinition = "TEXT") private String description;
    @Column(name = "is_active", nullable = false) @Builder.Default private Boolean isActive = true;
}
