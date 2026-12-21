package com.skillpilot.repository;

import com.skillpilot.entity.MarketSkillDemand;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MarketSkillDemandRepository extends JpaRepository<MarketSkillDemand, String> {

    @Query("SELECT d FROM MarketSkillDemand d WHERE d.career.id = :careerId ORDER BY d.demandShare DESC")
    List<MarketSkillDemand> findByCareerIdOrderByDemandShareDesc(@Param("careerId") String careerId);

    @Query("SELECT d FROM MarketSkillDemand d WHERE d.career.id = :careerId AND d.geography = :geography ORDER BY d.demandShare DESC")
    List<MarketSkillDemand> findByCareerIdAndGeographyOrderByDemandShareDesc(
            @Param("careerId") String careerId, 
            @Param("geography") String geography);
}

