package com.skillpilot.service.assessment;

import com.skillpilot.entity.User;
import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.entity.assessment.StudentInterestProfile;
import com.skillpilot.entity.assessment.StudentSkillEvidence;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.repository.assessment.StudentInterestProfileRepository;
import com.skillpilot.repository.assessment.StudentSkillEvidenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Phase 3 read-only integration contract for future Phase 4 Suitability & Readiness engines.
 * Performs ZERO scoring or ranking.
 */
@Service
@RequiredArgsConstructor
public class Phase3StudentProfileQueryService {

    private final UserRepository userRepo;
    private final StudentInterestProfileRepository profileRepo;
    private final StudentSkillEvidenceRepository evidenceRepo;
    private final ProgressiveAssessmentService assessmentService;

    public record AcademicSnapshot(String degreeLevel, String majorFieldOfStudy, Integer academicYear, Integer graduationYear) {}
    public record InterestSnapshot(
            String profileId,
            String versionCode,
            boolean isExploratory,
            Map<String, BigDecimal> riasecScores,
            Map<String, BigDecimal> workValues,
            Map<String, ProgressiveAssessmentService.DimensionCoverage> dimensionCoverage,
            BigDecimal overallCoveragePct
    ) {}
    public record EvidenceItemSnapshot(
            String id,
            String skillId,
            String skillName,
            Integer proficiencyLevel,
            AssessmentEnums.SkillEvidenceSource evidenceSource,
            AssessmentEnums.VerificationStatus verificationStatus,
            LocalDate evidenceDate
    ) {}
    public record Phase3StudentEvidenceSnapshot(
            String userId,
            AcademicSnapshot academicProfile,
            InterestSnapshot latestInterestProfile,
            List<EvidenceItemSnapshot> activeSkillEvidence
    ) {}

    @Transactional(readOnly = true)
    public Phase3StudentEvidenceSnapshot getEvidenceSnapshot(String userId) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        AcademicSnapshot academic = new AcademicSnapshot(
                user.getDegreeLevel(), user.getMajorFieldOfStudy(), user.getAcademicYear(), user.getGraduationYear());

        InterestSnapshot interest = profileRepo.findFirstByUserIdAndIsCurrentTrueOrderByCreatedAtDesc(userId)
                .map(this::toInterestSnapshot)
                .orElse(null);

        List<EvidenceItemSnapshot> evidence = evidenceRepo.findByUserIdAndIsArchivedFalseOrderByUpdatedAtDesc(userId)
                .stream()
                .map(this::toEvidenceSnapshot)
                .toList();

        return new Phase3StudentEvidenceSnapshot(userId, academic, interest, evidence);
    }

    private InterestSnapshot toInterestSnapshot(StudentInterestProfile p) {
        return new InterestSnapshot(
                p.getId(),
                p.getVersion().getVersionCode(),
                Boolean.TRUE.equals(p.getIsExploratory()),
                ProgressiveAssessmentService.extractRiasecMap(p),
                assessmentService.readWorkValues(p.getWorkValuesJson()),
                assessmentService.readCoverageMap(p.getDimensionCoverageJson()),
                p.getOverallCoveragePct()
        );
    }

    private EvidenceItemSnapshot toEvidenceSnapshot(StudentSkillEvidence e) {
        return new EvidenceItemSnapshot(
                e.getId(),
                e.getSkill().getId(),
                e.getSkill().getName(),
                e.getProficiencyLevel(),
                e.getEvidenceSource(),
                e.getVerificationStatus(),
                e.getEvidenceDate()
        );
    }
}
