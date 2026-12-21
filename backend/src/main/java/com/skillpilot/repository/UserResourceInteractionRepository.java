package com.skillpilot.repository;

import com.skillpilot.entity.LearningResourceInteractionType;
import com.skillpilot.entity.UserResourceInteraction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserResourceInteractionRepository extends JpaRepository<UserResourceInteraction, String> {

    List<UserResourceInteraction> findByUserId(String userId);

    @Query("SELECT uri FROM UserResourceInteraction uri " +
           "JOIN FETCH uri.resource r " +
           "WHERE uri.user.id = :userId AND uri.interactionType = :type " +
           "ORDER BY uri.createdAt DESC")
    List<UserResourceInteraction> findByUserIdAndInteractionType(
            @Param("userId") String userId, 
            @Param("type") LearningResourceInteractionType type);

    List<UserResourceInteraction> findByUserIdAndResourceId(String userId, String resourceId);

    Optional<UserResourceInteraction> findByUserIdAndResourceIdAndTaskIdAndInteractionType(
            String userId, String resourceId, String taskId, LearningResourceInteractionType interactionType);

    Optional<UserResourceInteraction> findByUserIdAndResourceIdAndInteractionType(
            String userId, String resourceId, LearningResourceInteractionType interactionType);
}
