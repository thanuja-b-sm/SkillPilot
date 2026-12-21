package com.skillpilot.repository;

import com.skillpilot.entity.CareerAlias;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CareerAliasRepository extends JpaRepository<CareerAlias, String> {

    @Query("SELECT a FROM CareerAlias a WHERE a.career.id = :careerId")
    List<CareerAlias> findByCareerId(@Param("careerId") String careerId);

    Optional<CareerAlias> findByAliasTitleIgnoreCase(String aliasTitle);

    @Query("SELECT COUNT(a) > 0 FROM CareerAlias a WHERE a.career.id = :careerId AND LOWER(a.aliasTitle) = LOWER(:aliasTitle)")
    boolean existsByCareerIdAndAliasTitleIgnoreCase(
            @Param("careerId") String careerId,
            @Param("aliasTitle") String aliasTitle);
}

