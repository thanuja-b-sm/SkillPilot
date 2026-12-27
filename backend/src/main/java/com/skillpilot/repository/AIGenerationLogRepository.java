package com.skillpilot.repository;

import com.skillpilot.entity.AIGenerationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AIGenerationLogRepository extends JpaRepository<AIGenerationLog, String> {

    List<AIGenerationLog> findByUserId(String userId);

    long countByStatus(String status);

    List<AIGenerationLog> findTop20ByOrderByCreatedAtDesc();

    @Query("SELECT AVG(l.latencyMs) FROM AIGenerationLog l WHERE l.latencyMs IS NOT NULL")
    Double findAverageLatencyMs();

    Optional<AIGenerationLog> findFirstByStatusOrderByCreatedAtDesc(String status);

    Optional<AIGenerationLog> findFirstByOrderByCreatedAtDesc();
}
