package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbSourceOccConceptRel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OkbSourceOccConceptRelRepository extends JpaRepository<OkbSourceOccConceptRel, String> {
    List<OkbSourceOccConceptRel> findByReleaseIdAndSourceOccupationId(String releaseId, String sourceOccId);

    List<OkbSourceOccConceptRel> findByReleaseIdAndSourceConceptId(String releaseId, String sourceConceptId);

    @Query("""
            SELECT r FROM OkbSourceOccConceptRel r
            JOIN FETCH r.sourceConcept c
            WHERE r.sourceOccupation.id = :sourceOccId
            """)
    Page<OkbSourceOccConceptRel> findBySourceOccupationIdWithConcept(
            @Param("sourceOccId") String sourceOccId,
            Pageable pageable);
}
