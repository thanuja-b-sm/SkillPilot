package com.skillpilot.repository;

import com.skillpilot.entity.SkillExternalMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SkillExternalMappingRepository extends JpaRepository<SkillExternalMapping, String> {

    @Query("SELECT m FROM SkillExternalMapping m WHERE m.skill.id = :skillId")
    List<SkillExternalMapping> findBySkillId(@Param("skillId") String skillId);

    List<SkillExternalMapping> findBySource(String source);

    Optional<SkillExternalMapping> findBySourceAndExternalId(String source, String externalId);

    @Query("SELECT COUNT(m) > 0 FROM SkillExternalMapping m WHERE m.skill.id = :skillId AND m.source = :source AND m.externalId = :externalId")
    boolean existsBySkillIdAndSourceAndExternalId(
            @Param("skillId") String skillId, 
            @Param("source") String source, 
            @Param("externalId") String externalId);
}

