package com.skillpilot.repository;

import com.skillpilot.entity.MarketObservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MarketObservationRepository extends JpaRepository<MarketObservation, String> {
    
    @Query("SELECT o FROM MarketObservation o WHERE o.career.id = :careerId ORDER BY o.retrievedAt DESC")
    List<MarketObservation> findByCareerIdOrderByRetrievedAtDesc(@Param("careerId") String careerId);

    @Query("SELECT o FROM MarketObservation o WHERE o.career.id = :careerId AND o.geography = :geography ORDER BY o.retrievedAt DESC")
    List<MarketObservation> findByCareerIdAndGeographyOrderByRetrievedAtDesc(
            @Param("careerId") String careerId, 
            @Param("geography") String geography);

    @Query("SELECT o FROM MarketObservation o WHERE o.career.id = :careerId AND o.metricType = :metricType ORDER BY o.retrievedAt DESC")
    List<MarketObservation> findByCareerIdAndMetricTypeOrderByRetrievedAtDesc(
            @Param("careerId") String careerId, 
            @Param("metricType") String metricType);

    @Query("SELECT o FROM MarketObservation o WHERE o.career.id = :careerId AND o.metricType = :metricType AND o.geography = :geography ORDER BY o.retrievedAt DESC")
    List<MarketObservation> findTop1ByCareerIdAndMetricTypeAndGeographyOrderByRetrievedAtDesc(
            @Param("careerId") String careerId, 
            @Param("metricType") String metricType, 
            @Param("geography") String geography);

    @Query("SELECT o FROM MarketObservation o WHERE o.career.id = :careerId AND o.metricType = :metricType ORDER BY o.retrievedAt DESC")
    List<MarketObservation> findTop1ByCareerIdAndMetricTypeOrderByRetrievedAtDesc(
            @Param("careerId") String careerId, 
            @Param("metricType") String metricType);

    List<MarketObservation> findBySource(String source);
}

