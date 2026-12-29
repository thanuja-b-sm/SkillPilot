package com.skillpilot.entity.assessment;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Table(name = "student_skill_evidence_audit")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class StudentSkillEvidenceAudit {
    @Id @Column(length = 64) private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evidence_id", nullable = false)
    private StudentSkillEvidence evidence;

    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "action_type", nullable = false, length = 32)
    private AssessmentEnums.EvidenceAuditAction actionType;

    @Column(name = "actor_id", nullable = false, length = 64) private String actorId;
    @Column(name = "previous_status", length = 24) private String previousStatus;
    @Column(name = "new_status", length = 24) private String newStatus;
    @Column(columnDefinition = "TEXT") private String rationale;
    @CreationTimestamp @Column(name = "created_at", nullable = false, updatable = false) private LocalDateTime createdAt;
}
