package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.entity.okb.OkbRawSourceRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OkbRawSourceRecordRepository extends JpaRepository<OkbRawSourceRecord, String> {
    List<OkbRawSourceRecord> findByReleaseIdAndExternalIdAndPayloadSha256(
            String releaseId, String externalId, String payloadSha256);

    List<OkbRawSourceRecord> findByReleaseIdAndResolutionStatus(
            String releaseId, OkbEnums.RawResolutionStatus resolutionStatus);

    @Query("""
            SELECT r FROM OkbRawSourceRecord r
            WHERE (:releaseId IS NULL OR r.release.id = :releaseId)
              AND (:resolutionStatus IS NULL OR r.resolutionStatus = :resolutionStatus)
              AND (:entityKind IS NULL OR UPPER(r.entityKind) = UPPER(:entityKind))
            """)
    Page<OkbRawSourceRecord> findFiltered(
            @Param("releaseId") String releaseId,
            @Param("resolutionStatus") OkbEnums.RawResolutionStatus resolutionStatus,
            @Param("entityKind") String entityKind,
            Pageable pageable);
}
