package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.entity.okb.OkbRawSourceRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OkbRawSourceRecordRepository extends JpaRepository<OkbRawSourceRecord, String> {
    List<OkbRawSourceRecord> findByReleaseIdAndExternalIdAndPayloadSha256(
            String releaseId, String externalId, String payloadSha256);

    List<OkbRawSourceRecord> findByReleaseIdAndResolutionStatus(
            String releaseId, OkbEnums.RawResolutionStatus resolutionStatus);
}
