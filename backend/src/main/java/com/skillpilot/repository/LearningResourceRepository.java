package com.skillpilot.repository;

import com.skillpilot.entity.LearningResource;
import com.skillpilot.entity.LearningResourceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LearningResourceRepository extends JpaRepository<LearningResource, String> {

    Optional<LearningResource> findByUrl(String url);

    boolean existsByUrl(String url);

    List<LearningResource> findByStatus(LearningResourceStatus status);

    @Query("SELECT lr FROM LearningResource lr WHERE " +
           "(:status IS NULL OR lr.status = :status) AND " +
           "(:search IS NULL OR LOWER(lr.title) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(lr.provider) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "ORDER BY lr.createdAt DESC")
    List<LearningResource> searchAdmin(@Param("search") String search, @Param("status") LearningResourceStatus status);
}
