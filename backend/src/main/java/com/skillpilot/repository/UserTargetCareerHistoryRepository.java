package com.skillpilot.repository;

import com.skillpilot.entity.UserTargetCareerHistory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserTargetCareerHistoryRepository extends JpaRepository<UserTargetCareerHistory, String> {
    @EntityGraph(attributePaths = {"career"})
    List<UserTargetCareerHistory> findByUserIdOrderBySelectedAtDesc(String userId);
}
