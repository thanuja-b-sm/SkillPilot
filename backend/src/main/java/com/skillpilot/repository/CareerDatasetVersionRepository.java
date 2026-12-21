package com.skillpilot.repository;

import com.skillpilot.entity.CareerDatasetVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CareerDatasetVersionRepository extends JpaRepository<CareerDatasetVersion, String> {
    Optional<CareerDatasetVersion> findByVersion(String version);
    Optional<CareerDatasetVersion> findFirstByStatusOrderByPublishedAtDesc(String status);
}
