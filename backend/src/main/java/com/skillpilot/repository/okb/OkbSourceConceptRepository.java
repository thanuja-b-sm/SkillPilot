package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.entity.okb.OkbSourceConcept;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OkbSourceConceptRepository extends JpaRepository<OkbSourceConcept, String> {
    Optional<OkbSourceConcept> findByReleaseIdAndExternalId(String releaseId, String externalId);

    List<OkbSourceConcept> findByReleaseIdAndConceptKind(String releaseId, OkbEnums.ConceptKind conceptKind);

    @Query("""
            SELECT c FROM OkbSourceConcept c
            WHERE (:releaseId IS NULL OR c.release.id = :releaseId)
              AND (:conceptKind IS NULL OR c.conceptKind = :conceptKind)
              AND (:query IS NULL
                   OR LOWER(c.preferredLabel) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR LOWER(c.externalId) LIKE LOWER(CONCAT('%', :query, '%')))
            """)
    Page<OkbSourceConcept> findFiltered(
            @Param("releaseId") String releaseId,
            @Param("conceptKind") OkbEnums.ConceptKind conceptKind,
            @Param("query") String query,
            Pageable pageable);
}
