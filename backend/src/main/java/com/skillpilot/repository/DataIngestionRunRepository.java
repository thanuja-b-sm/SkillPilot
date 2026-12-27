package com.skillpilot.repository;

import com.skillpilot.entity.DataIngestionRun;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DataIngestionRunRepository extends JpaRepository<DataIngestionRun, String> {
    Page<DataIngestionRun> findByOrderByStartedAtDesc(Pageable pageable);
    Page<DataIngestionRun> findBySourceOrderByStartedAtDesc(String source, Pageable pageable);
    List<DataIngestionRun> findTop5ByOrderByStartedAtDesc();
    Optional<DataIngestionRun> findTop1BySourceAndStatusOrderByStartedAtDesc(String source, String status);
}
