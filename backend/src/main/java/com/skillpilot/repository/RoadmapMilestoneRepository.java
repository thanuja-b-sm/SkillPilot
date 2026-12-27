package com.skillpilot.repository;

import com.skillpilot.entity.RoadmapMilestone;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RoadmapMilestoneRepository extends JpaRepository<RoadmapMilestone, String> {
    List<RoadmapMilestone> findByPhaseIdOrderByStartWeekAsc(String phaseId);

    @Override
    @EntityGraph(attributePaths = {"skill", "phase", "phase.roadmap", "phase.roadmap.user"})
    Optional<RoadmapMilestone> findById(String id);
}
