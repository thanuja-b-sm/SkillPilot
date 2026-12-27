package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "career_aliases", uniqueConstraints = {
    @UniqueConstraint(name = "uq_career_alias", columnNames = {"career_id", "alias_title"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerAlias {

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


    @Column(name = "alias_title", nullable = false, length = 150)
    private String aliasTitle;


    @Column(nullable = false, length = 32)
    @Builder.Default
    private String source = "MANUAL"; // ONET_ALT_TITLE, ESCO_ALT_LABEL, MANUAL

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
