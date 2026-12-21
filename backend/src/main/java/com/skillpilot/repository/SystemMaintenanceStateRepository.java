package com.skillpilot.repository;

import com.skillpilot.entity.SystemMaintenanceState;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SystemMaintenanceStateRepository extends JpaRepository<SystemMaintenanceState, String> {
}
