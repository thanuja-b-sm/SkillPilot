package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.entity.okb.OkbSkillMapping;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OkbSkillMappingRepository extends JpaRepository<OkbSkillMapping, String> {
    List<OkbSkillMapping> findByMappingKeyOrderByRevisionNumberDesc(String mappingKey);

    Optional<OkbSkillMapping> findByMappingKeyAndIsCurrentTrueAndReviewStatus(
            String mappingKey, OkbEnums.ReviewStatus reviewStatus);

    List<OkbSkillMapping> findBySkillIdAndIsCurrentTrue(String skillId);

    @Query("""
            SELECT m FROM OkbSkillMapping m
            WHERE (:skillId IS NULL OR m.skill.id = :skillId)
              AND (:provider IS NULL OR UPPER(m.provider) = UPPER(:provider))
              AND (:reviewStatus IS NULL OR m.reviewStatus = :reviewStatus)
              AND (:isCurrent IS NULL OR m.isCurrent = :isCurrent)
            """)
    Page<OkbSkillMapping> findFiltered(
            @Param("skillId") String skillId,
            @Param("provider") String provider,
            @Param("reviewStatus") OkbEnums.ReviewStatus reviewStatus,
            @Param("isCurrent") Boolean isCurrent,
            Pageable pageable);
}
