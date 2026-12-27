package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "career_education_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerEducationProfile {

    @Id
    @Column(length = 64)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "career_id", nullable = false)
    private Career career;

    @Column(name = "field_of_study", nullable = false, length = 100)
    private String fieldOfStudy;

    @Column(name = "relevance_tier", nullable = false, length = 20)
    private String relevanceTier; // PRIMARY, TRANSFERABLE, ADJACENT

    @Column(name = "relevance_score", nullable = false)
    private Double relevanceScore;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
