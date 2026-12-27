package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "algorithm_versions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AlgorithmVersion {

    @Id
    @Column(name = "id", length = 50, nullable = false)
    private String id;

    @Column(name = "version", length = 50, nullable = false, unique = true)
    private String version;

    @Column(name = "name", length = 100, nullable = false)
    private String name;

    @Column(name = "status", length = 20, nullable = false)
    private String status; // ACTIVE, DEPRECATED

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "released_at", nullable = false)
    private LocalDateTime releasedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
