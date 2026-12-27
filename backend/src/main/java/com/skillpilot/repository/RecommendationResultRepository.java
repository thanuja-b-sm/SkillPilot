package com.skillpilot.repository;

import com.skillpilot.entity.RecommendationResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RecommendationResultRepository extends JpaRepository<RecommendationResult, String> {
    
    @Query("SELECT r FROM RecommendationResult r JOIN FETCH r.career WHERE r.run.id = :runId ORDER BY r.rankPosition ASC")
    List<RecommendationResult> findByRunIdOrderByRankPositionAsc(@Param("runId") String runId);

    @Query("SELECT r FROM RecommendationResult r JOIN FETCH r.career WHERE r.run.id = :runId AND r.isExcluded = false ORDER BY r.rankPosition ASC")
    List<RecommendationResult> findByRunIdAndIsExcludedFalseOrderByRankPositionAsc(@Param("runId") String runId);

    @Query("SELECT r FROM RecommendationResult r JOIN FETCH r.career WHERE r.run.id = :runId")
    List<RecommendationResult> findByRunId(@Param("runId") String runId);
}
