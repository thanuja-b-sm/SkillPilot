package com.skillpilot.repository;

import com.skillpilot.entity.LearningResourceStatus;
import com.skillpilot.entity.RoadmapTaskResource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RoadmapTaskResourceRepository extends JpaRepository<RoadmapTaskResource, String> {

    List<RoadmapTaskResource> findByTaskId(String taskId);

    @Query("SELECT rtr FROM RoadmapTaskResource rtr " +
           "JOIN FETCH rtr.resource r " +
           "WHERE rtr.task.id = :taskId AND r.status = :status")
    List<RoadmapTaskResource> findByTaskIdAndResourceStatus(
            @Param("taskId") String taskId, 
            @Param("status") LearningResourceStatus status);

    Optional<RoadmapTaskResource> findByTaskIdAndResourceId(String taskId, String resourceId);

    void deleteByTaskId(String taskId);
}
