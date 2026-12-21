package com.skillpilot.repository;

import com.skillpilot.entity.AlgorithmVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AlgorithmVersionRepository extends JpaRepository<AlgorithmVersion, String> {
    Optional<AlgorithmVersion> findByVersion(String version);
    Optional<AlgorithmVersion> findFirstByStatusOrderByReleasedAtDesc(String status);
}
