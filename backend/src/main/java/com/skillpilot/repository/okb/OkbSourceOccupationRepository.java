package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbSourceOccupation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OkbSourceOccupationRepository extends JpaRepository<OkbSourceOccupation, String> {
    Optional<OkbSourceOccupation> findByReleaseIdAndExternalId(String releaseId, String externalId);

    List<OkbSourceOccupation> findByReleaseIdAndClassificationCodeStartingWith(String releaseId, String prefix);

    List<OkbSourceOccupation> findByReleaseId(String releaseId);

    @Query("""
            SELECT o FROM OkbSourceOccupation o
            WHERE (:releaseId IS NULL OR o.release.id = :releaseId)
              AND (:classificationPrefix IS NULL OR o.classificationCode LIKE CONCAT(:classificationPrefix, '%'))
              AND (:query IS NULL
                   OR LOWER(o.preferredLabel) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR LOWER(o.externalId) LIKE LOWER(CONCAT('%', :query, '%')))
            """)
    Page<OkbSourceOccupation> findFiltered(
            @Param("releaseId") String releaseId,
            @Param("classificationPrefix") String classificationPrefix,
            @Param("query") String query,
            Pageable pageable);
}
