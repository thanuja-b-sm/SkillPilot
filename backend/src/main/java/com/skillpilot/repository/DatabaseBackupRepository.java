package com.skillpilot.repository;

import com.skillpilot.entity.DatabaseBackup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DatabaseBackupRepository extends JpaRepository<DatabaseBackup, String> {
    List<DatabaseBackup> findAllByOrderByCreatedAtDesc();
}
