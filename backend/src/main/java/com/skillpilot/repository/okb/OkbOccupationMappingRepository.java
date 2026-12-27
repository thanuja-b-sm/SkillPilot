package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.entity.okb.OkbOccupationMapping;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OkbOccupationMappingRepository extends JpaRepository<OkbOccupationMapping, String> {
    List<OkbOccupationMapping> findByMappingKeyOrderByRevisionNumberDesc(String mappingKey);

    Optional<OkbOccupationMapping> findByMappingKeyAndIsCurrentTrueAndReviewStatus(
            String mappingKey, OkbEnums.ReviewStatus reviewStatus);

    List<OkbOccupationMapping> findByCareerIdAndIsCurrentTrue(String careerId);

    Optional<OkbOccupationMapping> findByMappingKeyAndRevisionNumber(String mappingKey, Integer revisionNumber);
}
