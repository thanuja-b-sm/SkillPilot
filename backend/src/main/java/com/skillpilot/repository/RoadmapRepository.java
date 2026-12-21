package com.skillpilot.repository;

import com.skillpilot.entity.Roadmap;
import com.skillpilot.entity.RoadmapStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RoadmapRepository extends JpaRepository<Roadmap, String> {

    @EntityGraph(attributePaths = {"career"})
    Optional<Roadmap> findFirstByUserIdAndStatusOrderByCreatedAtDesc(String userId, RoadmapStatus status);

    @Query("SELECT r FROM Roadmap r WHERE r.user.id = :userId AND r.career.id = :careerId AND r.status = :status ORDER BY r.createdAt DESC")
    List<Roadmap> findByUserIdAndCareerIdAndStatus(
            @Param("userId") String userId,
            @Param("careerId") String careerId,
            @Param("status") RoadmapStatus status);

    @Query("SELECT r FROM Roadmap r WHERE r.user.id = :userId AND r.career.id = :careerId ORDER BY r.createdAt DESC")
    List<Roadmap> findAllByUserIdAndCareerId(
            @Param("userId") String userId,
            @Param("careerId") String careerId);

    default Optional<Roadmap> findByUserIdAndCareerId(String userId, String careerId) {
        List<Roadmap> list = findAllByUserIdAndCareerId(userId, careerId);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    List<Roadmap> findByUserIdOrderByCreatedAtDesc(String userId);

    @Query("SELECT COUNT(r) FROM Roadmap r WHERE r.career.id = :careerId")
    long countByCareerId(@Param("careerId") String careerId);

    long countByStatus(RoadmapStatus status);
}
