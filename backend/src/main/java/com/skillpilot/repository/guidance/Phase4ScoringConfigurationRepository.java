package com.skillpilot.repository.guidance;

import com.skillpilot.entity.guidance.Phase4ScoringConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface Phase4ScoringConfigurationRepository extends JpaRepository<Phase4ScoringConfiguration, String> {
    Optional<Phase4ScoringConfiguration> findFirstByIsActiveTrue();
    Optional<Phase4ScoringConfiguration> findByConfigVersion(String configVersion);
    List<Phase4ScoringConfiguration> findAllByOrderByCreatedAtDesc();
}
