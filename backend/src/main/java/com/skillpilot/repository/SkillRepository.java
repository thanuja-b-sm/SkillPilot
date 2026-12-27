package com.skillpilot.repository;

import com.skillpilot.entity.Skill;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SkillRepository extends JpaRepository<Skill, String> {
    @EntityGraph(attributePaths = {"skillCategory"})
    List<Skill> findByIsActiveTrue();

    @EntityGraph(attributePaths = {"skillCategory"})
    List<Skill> findByIsActiveTrueOrderByNameAsc();

    @Override
    @EntityGraph(attributePaths = {"skillCategory"})
    Optional<Skill> findById(String id);

    @Override
    @EntityGraph(attributePaths = {"skillCategory"})
    List<Skill> findAll();

    long countByIsActiveTrue();
    Optional<Skill> findByName(String name);
    Optional<Skill> findByNameIgnoreCase(String name);
}
