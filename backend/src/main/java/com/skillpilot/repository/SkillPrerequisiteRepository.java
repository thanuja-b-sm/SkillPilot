package com.skillpilot.repository;

import com.skillpilot.entity.SkillPrerequisite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SkillPrerequisiteRepository extends JpaRepository<SkillPrerequisite, String> {
    List<SkillPrerequisite> findByIsActiveTrueOrderByPriorityOrderAsc();
    List<SkillPrerequisite> findBySkillIdAndIsActiveTrue(String skillId);
    List<SkillPrerequisite> findBySkillIdAndIsActiveTrueOrderByPriorityOrderAsc(String skillId);
    List<SkillPrerequisite> findByPrerequisiteSkillIdAndIsActiveTrue(String prerequisiteSkillId);
    java.util.Optional<SkillPrerequisite> findBySkillIdAndPrerequisiteSkillId(String skillId, String prerequisiteSkillId);
}
