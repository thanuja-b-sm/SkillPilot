package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbSourceOccConceptRel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OkbSourceOccConceptRelRepository extends JpaRepository<OkbSourceOccConceptRel, String> {
    List<OkbSourceOccConceptRel> findByReleaseIdAndSourceOccupationId(String releaseId, String sourceOccId);

    List<OkbSourceOccConceptRel> findByReleaseIdAndSourceConceptId(String releaseId, String sourceConceptId);
}
