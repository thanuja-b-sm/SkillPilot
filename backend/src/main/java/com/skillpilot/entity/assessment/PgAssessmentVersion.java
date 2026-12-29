package com.skillpilot.entity.assessment;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Table(name = "pg_assessment_versions")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PgAssessmentVersion {
    @Id @Column(length = 64) private String id;
    @Column(name = "version_code", nullable = false, unique = true, length = 64) private String versionCode;
    @Column(nullable = false, length = 150) private String title;

    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "instrument_status", nullable = false, length = 24)
    private AssessmentEnums.InstrumentStatus instrumentStatus;

    @Column(name = "is_exploratory", nullable = false) @Builder.Default private Boolean isExploratory = true;
    @Column(name = "disclaimer_text", nullable = false, columnDefinition = "TEXT") private String disclaimerText;
    @Column(name = "published_at") private LocalDateTime publishedAt;
    @CreationTimestamp @Column(name = "created_at", nullable = false, updatable = false) private LocalDateTime createdAt;
    @UpdateTimestamp @Column(name = "updated_at", nullable = false) private LocalDateTime updatedAt;
}
