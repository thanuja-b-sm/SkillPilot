package com.skillpilot.repository;

import com.skillpilot.entity.StagedCareerRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StagedCareerRecordRepository extends JpaRepository<StagedCareerRecord, String> {
    Page<StagedCareerRecord> findByReviewStatusOrderByCreatedAtDesc(String reviewStatus, Pageable pageable);
    Page<StagedCareerRecord> findByIngestionRunIdOrderByCreatedAtDesc(String ingestionRunId, Pageable pageable);
    List<StagedCareerRecord> findByReviewStatus(String reviewStatus);
    long countByReviewStatus(String reviewStatus);
    Optional<StagedCareerRecord> findBySourceAndSourceExternalId(String source, String sourceExternalId);
    boolean existsBySourceAndSourceExternalId(String source, String sourceExternalId);
    boolean existsBySourceAndSourceExternalIdAndIngestionRun_SourceVersionAndIngestionRun_TriggerType(
            String source, String sourceExternalId, String sourceVersion, String triggerType);
    Optional<StagedCareerRecord> findBySourceAndSourceExternalIdAndIngestionRun_SourceVersionAndIngestionRun_TriggerType(
            String source, String sourceExternalId, String sourceVersion, String triggerType);
    List<StagedCareerRecord> findBySourceAndSourceExternalIdAndIngestionRun_TriggerTypeNot(
            String source, String sourceExternalId, String excludedTriggerType);
    List<StagedCareerRecord> findByReviewStatusAndConfidence(String reviewStatus, String confidence);
}
