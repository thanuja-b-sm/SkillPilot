package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbSourceOccupation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OkbSourceOccupationRepository extends JpaRepository<OkbSourceOccupation, String> {
    Optional<OkbSourceOccupation> findByReleaseIdAndExternalId(String releaseId, String externalId);

    List<OkbSourceOccupation> findByReleaseIdAndClassificationCodeStartingWith(String releaseId, String prefix);
}
