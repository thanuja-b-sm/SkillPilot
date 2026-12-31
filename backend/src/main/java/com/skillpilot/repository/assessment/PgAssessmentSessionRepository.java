package com.skillpilot.repository.assessment;

import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.entity.assessment.PgAssessmentSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PgAssessmentSessionRepository extends JpaRepository<PgAssessmentSession, String> {
    List<PgAssessmentSession> findByUserIdOrderByStartedAtDesc(String userId);
    Optional<PgAssessmentSession> findByIdAndUserId(String id, String userId);
    Optional<PgAssessmentSession> findByUserIdAndIdempotencyKey(String userId, String idempotencyKey);
    Optional<PgAssessmentSession> findFirstByUserIdAndLevelAndStatusOrderByLastActivityAtDesc(
            String userId, AssessmentEnums.AssessmentLevel level, AssessmentEnums.SessionStatus status);
}
