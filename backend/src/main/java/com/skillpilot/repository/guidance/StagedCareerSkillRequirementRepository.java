package com.skillpilot.repository.guidance;

import com.skillpilot.entity.guidance.StagedCareerSkillRequirement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StagedCareerSkillRequirementRepository extends JpaRepository<StagedCareerSkillRequirement, String> {
    Optional<StagedCareerSkillRequirement> findByCareerIdAndSkillId(String careerId, String skillId);
    boolean existsByCareerIdAndSkillId(String careerId, String skillId);
    List<StagedCareerSkillRequirement> findByCareerIdOrderBySkillIdAsc(String careerId);
    List<StagedCareerSkillRequirement> findByReviewStatusOrderByCareerIdAscSkillIdAsc(String reviewStatus);
    List<StagedCareerSkillRequirement> findAllByOrderByCareerIdAscSkillIdAsc();
}
