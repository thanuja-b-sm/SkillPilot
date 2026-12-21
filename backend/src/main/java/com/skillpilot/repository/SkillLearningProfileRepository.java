package com.skillpilot.repository;

import com.skillpilot.entity.SkillLearningProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SkillLearningProfileRepository extends JpaRepository<SkillLearningProfile, String> {
    Optional<SkillLearningProfile> findBySkillIdAndIsActiveTrue(String skillId);
}
