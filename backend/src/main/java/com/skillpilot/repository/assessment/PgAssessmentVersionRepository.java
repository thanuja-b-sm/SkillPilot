package com.skillpilot.repository.assessment;

import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.entity.assessment.PgAssessmentVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PgAssessmentVersionRepository extends JpaRepository<PgAssessmentVersion, String> {
    Optional<PgAssessmentVersion> findFirstByInstrumentStatusOrderByPublishedAtDesc(
            AssessmentEnums.InstrumentStatus status);
    Optional<PgAssessmentVersion> findByVersionCode(String versionCode);
    List<PgAssessmentVersion> findAllByOrderByCreatedAtDesc();
}
