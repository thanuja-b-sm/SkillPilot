package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "career_external_mappings", uniqueConstraints = {
    @UniqueConstraint(name = "uq_career_source_ext", columnNames = {"career_id", "source", "external_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerExternalMapping {

    @Id
    @Column(length = 36)
    private String id;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "career_id", nullable = false)
    private Career career;

    @Transient
    public String getCareerId() {
        return career != null ? career.getId() : null;
    }

    @Transient
    public String getCareerTitle() {
        return career != null ? career.getTitle() : null;
    }


    @Column(nullable = false, length = 32)

    private String source; // ONET, ESCO, BLS, ILOSTAT, DCS, ADZUNA

    @Column(name = "external_id", nullable = false, length = 100)
    private String externalId;

    @Column(name = "source_version", length = 50)
    private String sourceVersion;

    @Column(name = "mapping_confidence", nullable = false, length = 20)
    @Builder.Default
    private String mappingConfidence = "HIGH"; // HIGH, MEDIUM, LOW

    @Column(name = "review_status", nullable = false, length = 32)
    @Builder.Default
    private String reviewStatus = "PENDING_REVIEW"; // VERIFIED, PENDING_REVIEW, AMBIGUOUS_SHARED_CODE, REJECTED

    @Column(name = "mapping_rationale", length = 500)
    private String mappingRationale;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
