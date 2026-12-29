package com.skillpilot.repository.assessment;

import com.skillpilot.entity.assessment.StudentInterestProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentInterestProfileRepository extends JpaRepository<StudentInterestProfile, String> {
    Optional<StudentInterestProfile> findFirstByUserIdAndIsCurrentTrueOrderByCreatedAtDesc(String userId);
    List<StudentInterestProfile> findByUserIdOrderByCreatedAtDesc(String userId);
    Optional<StudentInterestProfile> findBySessionId(String sessionId);
}
