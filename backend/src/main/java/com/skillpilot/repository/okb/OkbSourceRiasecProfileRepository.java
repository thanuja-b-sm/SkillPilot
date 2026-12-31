package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbSourceRiasecProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OkbSourceRiasecProfileRepository extends JpaRepository<OkbSourceRiasecProfile, String> {
    Optional<OkbSourceRiasecProfile> findByReleaseIdAndSourceOccupationId(String releaseId, String sourceOccId);
}
