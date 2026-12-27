package com.skillpilot.repository;

import com.skillpilot.entity.CareerExternalMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CareerExternalMappingRepository extends JpaRepository<CareerExternalMapping, String> {
    
    @Query("SELECT m FROM CareerExternalMapping m WHERE m.career.id = :careerId")
    List<CareerExternalMapping> findByCareerId(@Param("careerId") String careerId);

    List<CareerExternalMapping> findBySource(String source);

    List<CareerExternalMapping> findBySourceAndExternalId(String source, String externalId);

    @Query("SELECT m FROM CareerExternalMapping m WHERE m.career.id = :careerId AND m.source = :source AND m.externalId = :externalId")
    Optional<CareerExternalMapping> findByCareerIdAndSourceAndExternalId(
            @Param("careerId") String careerId,
            @Param("source") String source,
            @Param("externalId") String externalId);

    @Query("SELECT COUNT(m) > 0 FROM CareerExternalMapping m WHERE m.career.id = :careerId AND m.source = :source AND m.externalId = :externalId")
    boolean existsByCareerIdAndSourceAndExternalId(
            @Param("careerId") String careerId,
            @Param("source") String source,
            @Param("externalId") String externalId);
}

