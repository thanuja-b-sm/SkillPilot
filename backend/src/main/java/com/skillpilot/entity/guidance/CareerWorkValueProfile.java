package com.skillpilot.entity.guidance;

import com.skillpilot.entity.Career;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "career_work_value_profiles", uniqueConstraints = {
        @UniqueConstraint(name = "uq_cwvp_career_value", columnNames = {"career_id", "value_code"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerWorkValueProfile {

    @Id
    @Column(length = 64)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "career_id", nullable = false)
    private Career career;

    @Column(name = "value_code", nullable = false, length = 32)
    private String valueCode;

    @Column(name = "target_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal targetScore;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "review_status", nullable = false, length = 32)
    @Builder.Default
    private GuidanceEnums.WorkValueReviewStatus reviewStatus = GuidanceEnums.WorkValueReviewStatus.PENDING_REVIEW;

    @Column(name = "source_note", length = 500)
    private String sourceNote;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
