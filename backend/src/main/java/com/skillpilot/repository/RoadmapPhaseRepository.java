package com.skillpilot.repository;

import com.skillpilot.entity.RoadmapPhase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RoadmapPhaseRepository extends JpaRepository<RoadmapPhase, String> {
    List<RoadmapPhase> findByRoadmapIdOrderByPhaseOrderAsc(String roadmapId);
}
