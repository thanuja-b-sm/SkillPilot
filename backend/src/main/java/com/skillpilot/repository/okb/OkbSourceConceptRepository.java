package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.entity.okb.OkbSourceConcept;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OkbSourceConceptRepository extends JpaRepository<OkbSourceConcept, String> {
    Optional<OkbSourceConcept> findByReleaseIdAndExternalId(String releaseId, String externalId);

    List<OkbSourceConcept> findByReleaseIdAndConceptKind(String releaseId, OkbEnums.ConceptKind conceptKind);
}
