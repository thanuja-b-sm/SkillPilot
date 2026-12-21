package com.skillpilot.repository;

import com.skillpilot.entity.RoadmapItemStatus;
import com.skillpilot.entity.RoadmapTask;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RoadmapTaskRepository extends JpaRepository<RoadmapTask, String> {

    @Override
    @EntityGraph(attributePaths = {"milestone", "milestone.phase", "milestone.phase.roadmap", "milestone.phase.roadmap.user"})
    Optional<RoadmapTask> findById(String id);

    List<RoadmapTask> findByMilestoneIdOrderByTaskOrderAsc(String milestoneId);

    @Query("SELECT t FROM RoadmapTask t WHERE t.milestone.phase.roadmap.id = :roadmapId ORDER BY t.plannedWeek ASC, t.taskOrder ASC")
    List<RoadmapTask> findAllByRoadmapId(@Param("roadmapId") String roadmapId);

    @Query("SELECT t FROM RoadmapTask t WHERE t.milestone.phase.roadmap.id = :roadmapId AND t.plannedWeek = :week ORDER BY t.taskOrder ASC")
    List<RoadmapTask> findByRoadmapIdAndPlannedWeek(@Param("roadmapId") String roadmapId, @Param("week") int week);

    @Query("SELECT COUNT(t) FROM RoadmapTask t WHERE t.milestone.phase.roadmap.id = :roadmapId AND t.status = :status")
    long countByRoadmapIdAndStatus(@Param("roadmapId") String roadmapId, @Param("status") RoadmapItemStatus status);
}
