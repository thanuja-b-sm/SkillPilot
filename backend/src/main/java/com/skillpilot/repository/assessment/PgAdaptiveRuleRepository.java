package com.skillpilot.repository.assessment;

import com.skillpilot.entity.assessment.PgAdaptiveRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PgAdaptiveRuleRepository extends JpaRepository<PgAdaptiveRule, String> {
    List<PgAdaptiveRule> findByVersionIdAndIsActiveTrueOrderByPriorityAsc(String versionId);
}
