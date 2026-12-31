package com.skillpilot.repository.assessment;

import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.entity.assessment.StudentSkillEvidence;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentSkillEvidenceRepository extends JpaRepository<StudentSkillEvidence, String> {
    Optional<StudentSkillEvidence> findByIdAndUserId(String id, String userId);
    List<StudentSkillEvidence> findByUserIdAndIsArchivedFalseOrderByUpdatedAtDesc(String userId);

    @Query("""
            SELECT e FROM StudentSkillEvidence e
            JOIN FETCH e.skill s
            WHERE e.user.id = :userId
              AND e.isArchived = false
              AND (:skillId IS NULL OR s.id = :skillId)
              AND (:evidenceSource IS NULL OR e.evidenceSource = :evidenceSource)
              AND (:verificationStatus IS NULL OR e.verificationStatus = :verificationStatus)
            """)
    Page<StudentSkillEvidence> findActiveForUser(
            @Param("userId") String userId,
            @Param("skillId") String skillId,
            @Param("evidenceSource") AssessmentEnums.SkillEvidenceSource evidenceSource,
            @Param("verificationStatus") AssessmentEnums.VerificationStatus verificationStatus,
            Pageable pageable);

    @Query("""
            SELECT e FROM StudentSkillEvidence e
            JOIN FETCH e.skill s
            JOIN FETCH e.user u
            WHERE e.isArchived = false
              AND (:skillId IS NULL OR s.id = :skillId)
              AND (:evidenceSource IS NULL OR e.evidenceSource = :evidenceSource)
              AND (:verificationStatus IS NULL OR e.verificationStatus = :verificationStatus)
            """)
    Page<StudentSkillEvidence> findActiveForAdmin(
            @Param("skillId") String skillId,
            @Param("evidenceSource") AssessmentEnums.SkillEvidenceSource evidenceSource,
            @Param("verificationStatus") AssessmentEnums.VerificationStatus verificationStatus,
            Pageable pageable);
}
