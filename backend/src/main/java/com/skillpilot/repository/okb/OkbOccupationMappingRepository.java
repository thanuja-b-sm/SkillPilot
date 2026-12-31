package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.entity.okb.OkbOccupationMapping;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OkbOccupationMappingRepository extends JpaRepository<OkbOccupationMapping, String> {
    List<OkbOccupationMapping> findByMappingKeyOrderByRevisionNumberDesc(String mappingKey);

    Optional<OkbOccupationMapping> findByMappingKeyAndIsCurrentTrueAndReviewStatus(
            String mappingKey, OkbEnums.ReviewStatus reviewStatus);

    List<OkbOccupationMapping> findByCareerIdAndIsCurrentTrue(String careerId);

    Optional<OkbOccupationMapping> findByMappingKeyAndRevisionNumber(String mappingKey, Integer revisionNumber);

    @Query("""
            SELECT m FROM OkbOccupationMapping m
            WHERE (:careerId IS NULL OR m.career.id = :careerId)
              AND (:provider IS NULL OR UPPER(m.provider) = UPPER(:provider))
              AND (:reviewStatus IS NULL OR m.reviewStatus = :reviewStatus)
              AND (:isCurrent IS NULL OR m.isCurrent = :isCurrent)
            """)
    Page<OkbOccupationMapping> findFiltered(
            @Param("careerId") String careerId,
            @Param("provider") String provider,
            @Param("reviewStatus") OkbEnums.ReviewStatus reviewStatus,
            @Param("isCurrent") Boolean isCurrent,
            Pageable pageable);
}
