package com.skillpilot.repository;

import com.skillpilot.entity.ProductEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ProductEventRepository extends JpaRepository<ProductEvent, String> {

    boolean existsByIdempotencyKey(String idempotencyKey);

    Optional<ProductEvent> findByIdempotencyKey(String idempotencyKey);

    long countByOccurredAtAfter(LocalDateTime since);

    long countByEventNameAndOccurredAtAfter(String eventName, LocalDateTime since);

    @Query("SELECT COUNT(DISTINCT pe.userId) FROM ProductEvent pe WHERE pe.occurredAt >= :since AND pe.userId IS NOT NULL")
    Long countDistinctActiveUsersSince(@Param("since") LocalDateTime since);

    @Query("SELECT COUNT(DISTINCT pe.userId) FROM ProductEvent pe WHERE pe.eventName = :eventName AND pe.occurredAt >= :since AND pe.userId IS NOT NULL")
    Long countDistinctUsersForEventSince(@Param("eventName") String eventName, @Param("since") LocalDateTime since);

    @Query("SELECT pe.eventName, COUNT(pe), COUNT(DISTINCT pe.userId) FROM ProductEvent pe WHERE pe.occurredAt >= :since GROUP BY pe.eventName")
    List<Object[]> countGroupedByEventSince(@Param("since") LocalDateTime since);

    @Query("SELECT pe.feature, COUNT(pe), COUNT(DISTINCT pe.userId) FROM ProductEvent pe WHERE pe.occurredAt >= :since GROUP BY pe.feature")
    List<Object[]> countGroupedByFeatureSince(@Param("since") LocalDateTime since);

    @Query("SELECT pe.entityId, COUNT(pe), COUNT(DISTINCT pe.userId) FROM ProductEvent pe WHERE pe.eventName = :eventName AND pe.entityId IS NOT NULL AND pe.occurredAt >= :since GROUP BY pe.entityId ORDER BY COUNT(pe) DESC")
    List<Object[]> findTopEntitiesForEventSince(@Param("eventName") String eventName, @Param("since") LocalDateTime since, Pageable pageable);

    @Query(value = "SELECT CAST(occurred_at AS DATE) as event_date, COUNT(*) as cnt, COUNT(DISTINCT user_id) as ucnt FROM product_events WHERE occurred_at >= :since GROUP BY CAST(occurred_at AS DATE) ORDER BY event_date ASC", nativeQuery = true)
    List<Object[]> getDailyEventCountsSince(@Param("since") LocalDateTime since);

    @Query("SELECT COUNT(pe) FROM ProductEvent pe WHERE pe.occurredAt > :futureCutoff")
    Long countFutureEvents(@Param("futureCutoff") LocalDateTime futureCutoff);

    Page<ProductEvent> findAllByOrderByOccurredAtDesc(Pageable pageable);
}
