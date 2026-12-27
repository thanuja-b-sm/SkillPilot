package com.skillpilot.repository;

import com.skillpilot.entity.LearningResourceSkill;
import com.skillpilot.entity.LearningResourceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LearningResourceSkillRepository extends JpaRepository<LearningResourceSkill, String> {

    List<LearningResourceSkill> findBySkillId(String skillId);

    @Query("SELECT lrs FROM LearningResourceSkill lrs " +
           "JOIN FETCH lrs.resource r " +
           "WHERE lrs.skill.id = :skillId AND r.status = :status")
    List<LearningResourceSkill> findBySkillIdAndResourceStatus(
            @Param("skillId") String skillId, 
            @Param("status") LearningResourceStatus status);

    List<LearningResourceSkill> findByResourceId(String resourceId);

    Optional<LearningResourceSkill> findByResourceIdAndSkillId(String resourceId, String skillId);

    void deleteByResourceId(String resourceId);
}
