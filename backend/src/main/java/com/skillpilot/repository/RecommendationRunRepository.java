package com.skillpilot.repository;

import com.skillpilot.entity.RecommendationRun;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RecommendationRunRepository extends JpaRepository<RecommendationRun, String> {
    Optional<RecommendationRun> findFirstByUserIdAndStatusOrderByGeneratedAtDesc(String userId, String status);
    Optional<RecommendationRun> findFirstByUserIdOrderByGeneratedAtDesc(String userId);
    Optional<RecommendationRun> findByIdAndUserId(String id, String userId);
    Page<RecommendationRun> findByUserIdOrderByGeneratedAtDesc(String userId, Pageable pageable);
    List<RecommendationRun> findByUserIdOrderByGeneratedAtDesc(String userId);
    List<RecommendationRun> findByUserIdAndStatus(String userId, String status);
    long countByUserId(String userId);
}
