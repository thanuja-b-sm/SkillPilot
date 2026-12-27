package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.entity.okb.OkbSkillMapping;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OkbSkillMappingRepository extends JpaRepository<OkbSkillMapping, String> {
    List<OkbSkillMapping> findByMappingKeyOrderByRevisionNumberDesc(String mappingKey);

    Optional<OkbSkillMapping> findByMappingKeyAndIsCurrentTrueAndReviewStatus(
            String mappingKey, OkbEnums.ReviewStatus reviewStatus);

    List<OkbSkillMapping> findBySkillIdAndIsCurrentTrue(String skillId);
}
