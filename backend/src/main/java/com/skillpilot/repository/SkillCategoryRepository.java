package com.skillpilot.repository;

import com.skillpilot.entity.SkillCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SkillCategoryRepository extends JpaRepository<SkillCategory, String> {
    List<SkillCategory> findByIsActiveTrueOrderByDisplayOrderAsc();
    Optional<SkillCategory> findByName(String name);
}
