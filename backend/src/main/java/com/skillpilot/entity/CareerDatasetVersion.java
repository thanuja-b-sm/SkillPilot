package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "career_dataset_versions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerDatasetVersion {

    @Id
    @Column(name = "id", length = 50, nullable = false)
    private String id;

    @Column(name = "version", length = 50, nullable = false, unique = true)
    private String version;

    @Column(name = "name", length = 100, nullable = false)
    private String name;

    @Column(name = "status", length = 20, nullable = false)
    private String status; // ACTIVE, ARCHIVED

    @Column(name = "career_count", nullable = false)
    private Integer careerCount;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "published_at", nullable = false)
    private LocalDateTime publishedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
