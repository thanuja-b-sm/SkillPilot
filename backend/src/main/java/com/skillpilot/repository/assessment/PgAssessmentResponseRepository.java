package com.skillpilot.repository.assessment;

import com.skillpilot.entity.assessment.PgAssessmentResponse;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PgAssessmentResponseRepository extends JpaRepository<PgAssessmentResponse, String> {
    List<PgAssessmentResponse> findBySessionIdOrderByAnsweredAtAsc(String sessionId);
    Optional<PgAssessmentResponse> findBySessionIdAndItemId(String sessionId, String itemId);
    long countBySessionId(String sessionId);
}
