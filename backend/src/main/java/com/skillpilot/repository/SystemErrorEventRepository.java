package com.skillpilot.repository;

import com.skillpilot.entity.SystemErrorEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SystemErrorEventRepository extends JpaRepository<SystemErrorEvent, String> {
    Page<SystemErrorEvent> findAllByOrderByTimestampDesc(Pageable pageable);
    List<SystemErrorEvent> findTop20ByOrderByTimestampDesc();
    List<SystemErrorEvent> findByIsResolvedFalseOrderByTimestampDesc();
    long countByIsResolvedFalse();
}
