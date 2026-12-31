package com.skillpilot.repository.assessment;

import com.skillpilot.entity.assessment.PgAssessmentOption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface PgAssessmentOptionRepository extends JpaRepository<PgAssessmentOption, String> {
    List<PgAssessmentOption> findByItemIdOrderByDisplayOrderAsc(String itemId);
    List<PgAssessmentOption> findByItemIdInOrderByItemIdAscDisplayOrderAsc(Collection<String> itemIds);
}
