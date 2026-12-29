package com.skillpilot.entity.assessment;

import com.skillpilot.entity.User;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Table(name = "pg_assessment_sessions", uniqueConstraints = {
    @UniqueConstraint(name = "uq_pg_sess_user_idem", columnNames = {"user_id", "idempotency_key"})
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PgAssessmentSession {
    @Id @Column(length = 64) private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false)
    private PgAssessmentVersion version;

    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 16)
    private AssessmentEnums.AssessmentLevel level;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_session_id")
    private PgAssessmentSession parentSession;

    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 24)
    private AssessmentEnums.SessionStatus status;

    @Column(name = "assigned_item_codes_json", nullable = false, columnDefinition = "TEXT")
    private String assignedItemCodesJson;

    @Column(name = "triggered_rule_codes_json", columnDefinition = "TEXT")
    private String triggeredRuleCodesJson;

    @Column(name = "answered_count", nullable = false) @Builder.Default private Integer answeredCount = 0;
    @Column(name = "total_assigned_count", nullable = false) private Integer totalAssignedCount;
    @Column(name = "idempotency_key", length = 64) private String idempotencyKey;
    @Column(name = "started_at", nullable = false) private LocalDateTime startedAt;
    @Column(name = "last_activity_at", nullable = false) private LocalDateTime lastActivityAt;
    @Column(name = "completed_at") private LocalDateTime completedAt;
}
