package com.skillpilot.repository.guidance;

import com.skillpilot.entity.guidance.Phase4GuidanceEvaluation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface Phase4GuidanceEvaluationRepository extends JpaRepository<Phase4GuidanceEvaluation, String> {
    List<Phase4GuidanceEvaluation> findByUserIdAndIsCurrentTrueOrderByCreatedAtDesc(String userId);
    Optional<Phase4GuidanceEvaluation> findFirstByUserIdAndCareerIdAndIsCurrentTrue(String userId, String careerId);
    List<Phase4GuidanceEvaluation> findByUserIdAndCareerIdOrderByCreatedAtDesc(String userId, String careerId);
}
