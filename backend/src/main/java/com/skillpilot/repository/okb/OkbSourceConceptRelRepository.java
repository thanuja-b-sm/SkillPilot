package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbSourceConceptRel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OkbSourceConceptRelRepository extends JpaRepository<OkbSourceConceptRel, String> {
    List<OkbSourceConceptRel> findByReleaseIdAndFromConceptId(String releaseId, String fromConceptId);

    List<OkbSourceConceptRel> findByReleaseIdAndToConceptId(String releaseId, String toConceptId);
}
