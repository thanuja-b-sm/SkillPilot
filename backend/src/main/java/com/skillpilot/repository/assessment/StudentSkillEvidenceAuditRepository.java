package com.skillpilot.repository.assessment;

import com.skillpilot.entity.assessment.StudentSkillEvidenceAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentSkillEvidenceAuditRepository extends JpaRepository<StudentSkillEvidenceAudit, String> {
    List<StudentSkillEvidenceAudit> findByEvidenceIdOrderByCreatedAtDesc(String evidenceId);
}
