package com.skillpilot.entity.okb;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "okb_source_riasec_profiles", uniqueConstraints = {
    @UniqueConstraint(name = "uq_okb_srp_release_occ", columnNames = {"release_id", "source_occ_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OkbSourceRiasecProfile {

    @Id
    @Column(length = 64)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "release_id", nullable = false)
    private OkbDatasetRelease release;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_occ_id", nullable = false)
    private OkbSourceOccupation sourceOccupation;

    @Column(name = "r_score", precision = 5, scale = 2)
    private BigDecimal rScore;

    @Column(name = "i_score", precision = 5, scale = 2)
    private BigDecimal iScore;

    @Column(name = "a_score", precision = 5, scale = 2)
    private BigDecimal aScore;

    @Column(name = "s_score", precision = 5, scale = 2)
    private BigDecimal sScore;

    @Column(name = "e_score", precision = 5, scale = 2)
    private BigDecimal eScore;

    @Column(name = "c_score", precision = 5, scale = 2)
    private BigDecimal cScore;

    @Column(name = "scale_name", length = 64)
    private String scaleName;

    @Column(name = "date_updated", length = 32)
    private String dateUpdated;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_raw_id")
    private OkbRawSourceRecord sourceRawRecord;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
