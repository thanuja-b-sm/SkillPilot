package com.skillpilot.repository;

import com.skillpilot.entity.RoadmapActivity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RoadmapActivityRepository extends JpaRepository<RoadmapActivity, String> {
    List<RoadmapActivity> findByRoadmapIdOrderByCreatedAtDesc(String roadmapId);
}
