package com.skillpilot.entity.assessment;

import com.skillpilot.entity.User;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "student_interest_profiles", uniqueConstraints = {
    @UniqueConstraint(name = "uq_sip_session", columnNames = {"session_id"})
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class StudentInterestProfile {
    @Id @Column(length = 64) private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private PgAssessmentSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false)
    private PgAssessmentVersion version;

    @Column(name = "is_current", nullable = false) @Builder.Default private Boolean isCurrent = true;
    @Column(name = "is_exploratory", nullable = false) @Builder.Default private Boolean isExploratory = true;

    @Column(name = "r_score", precision = 5, scale = 2) private BigDecimal rScore;
    @Column(name = "i_score", precision = 5, scale = 2) private BigDecimal iScore;
    @Column(name = "a_score", precision = 5, scale = 2) private BigDecimal aScore;
    @Column(name = "s_score", precision = 5, scale = 2) private BigDecimal sScore;
    @Column(name = "e_score", precision = 5, scale = 2) private BigDecimal eScore;
    @Column(name = "c_score", precision = 5, scale = 2) private BigDecimal cScore;

    @Column(name = "dimension_coverage_json", nullable = false, columnDefinition = "TEXT")
    private String dimensionCoverageJson;

    @Column(name = "work_values_json", columnDefinition = "TEXT")
    private String workValuesJson;

    @Column(name = "overall_coverage_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal overallCoveragePct;

    @CreationTimestamp @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
