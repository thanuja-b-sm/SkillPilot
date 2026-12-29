package com.skillpilot.repository.assessment;

import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.entity.assessment.PgAssessmentItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PgAssessmentItemRepository extends JpaRepository<PgAssessmentItem, String> {
    List<PgAssessmentItem> findByVersionIdAndLevelAndIsActiveTrueOrderByDisplayOrderAsc(
            String versionId, AssessmentEnums.AssessmentLevel level);
    List<PgAssessmentItem> findByVersionIdAndIsActiveTrueOrderByDisplayOrderAsc(String versionId);
    Optional<PgAssessmentItem> findByVersionIdAndItemCode(String versionId, String itemCode);
    long countByVersionId(String versionId);
}
