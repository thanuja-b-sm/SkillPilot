package com.skillpilot.entity.okb;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "okb_raw_source_records", uniqueConstraints = {
    @UniqueConstraint(name = "uq_okb_raw_file_row", columnNames = {"release_id", "source_file", "source_row_number"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OkbRawSourceRecord {

    @Id
    @Column(length = 64)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "release_id", nullable = false)
    private OkbDatasetRelease release;

    @Column(name = "source_file", nullable = false, length = 255)
    private String sourceFile;

    @Column(name = "source_row_number", nullable = false)
    private Integer sourceRowNumber;

    @Column(name = "entity_kind", nullable = false, length = 32)
    private String entityKind;

    @Column(name = "external_id", nullable = false, length = 255)
    private String externalId;

    @Column(name = "payload_sha256", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String payloadSha256;

    @Column(name = "raw_payload_json", nullable = false, columnDefinition = "LONGTEXT")
    private String rawPayloadJson;

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "resolution_status", nullable = false, length = 32)
    @Builder.Default
    private OkbEnums.RawResolutionStatus resolutionStatus = OkbEnums.RawResolutionStatus.PENDING;

    @Column(name = "canonical_entity_id", length = 64)
    private String canonicalEntityId;

    @Column(name = "quarantine_reason", length = 500)
    private String quarantineReason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
