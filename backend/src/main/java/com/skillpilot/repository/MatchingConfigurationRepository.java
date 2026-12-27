package com.skillpilot.repository;

import com.skillpilot.entity.MatchingConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MatchingConfigurationRepository extends JpaRepository<MatchingConfiguration, String> {
    Optional<MatchingConfiguration> findByVersion(String version);
    Optional<MatchingConfiguration> findFirstByStatusOrderByPublishedAtDesc(String status);
    List<MatchingConfiguration> findAllByOrderByPublishedAtDesc();
}
