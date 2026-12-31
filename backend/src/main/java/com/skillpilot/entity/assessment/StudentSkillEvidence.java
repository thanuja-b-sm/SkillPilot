package com.skillpilot.entity.assessment;

import com.skillpilot.entity.Skill;
import com.skillpilot.entity.User;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "student_skill_evidence")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class StudentSkillEvidence {
    @Id @Column(length = 64) private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Column(name = "proficiency_level")
    private Integer proficiencyLevel; // null = UNASSESSED, 0..5 = explicit anchored proficiency

    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "evidence_source", nullable = false, length = 32)
    private AssessmentEnums.SkillEvidenceSource evidenceSource;

    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "verification_status", nullable = false, length = 24)
    @Builder.Default
    private AssessmentEnums.VerificationStatus verificationStatus = AssessmentEnums.VerificationStatus.UNVERIFIED;

    @Column(nullable = false, length = 200) private String title;
    @Column(columnDefinition = "TEXT") private String description;
    @Column(name = "artifact_url", length = 500) private String artifactUrl;
    @Column(length = 150) private String issuer;
    @Column(name = "evidence_date") private LocalDate evidenceDate;
    @Column(name = "verified_by", length = 64) private String verifiedBy;
    @Column(name = "verified_at") private LocalDateTime verifiedAt;
    @Column(name = "verification_rationale", columnDefinition = "TEXT") private String verificationRationale;
    @Column(name = "is_archived", nullable = false) @Builder.Default private Boolean isArchived = false;

    @CreationTimestamp @Column(name = "created_at", nullable = false, updatable = false) private LocalDateTime createdAt;
    @UpdateTimestamp @Column(name = "updated_at", nullable = false) private LocalDateTime updatedAt;
}
