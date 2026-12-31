package com.skillpilot.entity.assessment;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "pg_assessment_responses", uniqueConstraints = {
    @UniqueConstraint(name = "uq_pg_resp_sess_item", columnNames = {"session_id", "item_id"})
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PgAssessmentResponse {
    @Id @Column(length = 64) private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private PgAssessmentSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private PgAssessmentItem item;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "option_id", nullable = false)
    private PgAssessmentOption option;

    @Column(name = "numeric_value", nullable = false) private Integer numericValue;
    @Column(name = "answered_at", nullable = false) private LocalDateTime answeredAt;
    @Column(name = "updated_at", nullable = false) private LocalDateTime updatedAt;
}
