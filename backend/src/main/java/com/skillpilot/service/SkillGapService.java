package com.skillpilot.service;

import com.skillpilot.dto.response.SkillGapAnalysisResponse;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.EvidenceConfidence;
import com.skillpilot.entity.EvidenceSource;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserTargetCareer;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.repository.UserTargetCareerRepository;
import com.skillpilot.service.assessment.Phase3StudentProfileQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Authoritative Skill Gap Bridge backed EXCLUSIVELY by Phase 3 student_skill_evidence.
 * Zero dependency on legacy user_skills or legacy JPA entities.
 */
@Service
@RequiredArgsConstructor
public class SkillGapService {

    private final UserTargetCareerRepository userTargetCareerRepository;
    private final CareerRepository careerRepository;
    private final UserRepository userRepository;
    private final SkillGapAnalysisEngine skillGapAnalysisEngine;
    private final Phase3StudentProfileQueryService phase3QueryService;

    @Transactional(readOnly = true)
    public SkillGapAnalysisResponse getSkillGapForTargetCareer(String userId) {
        UserTargetCareer targetCareer = userTargetCareerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("TargetCareer", "userId", userId));

        return computeAnalysis(userId, targetCareer.getCareer());
    }

    @Transactional(readOnly = true)
    public SkillGapAnalysisResponse getSkillGapForCareer(String userId, String careerId) {
        Career career = careerRepository.findById(careerId)
                .orElseThrow(() -> new ResourceNotFoundException("Career", "id", careerId));

        if (!Boolean.TRUE.equals(career.getIsActive())) {
            throw new BadRequestException("Requested career is inactive.");
        }

        return computeAnalysis(userId, career);
    }

    private SkillGapAnalysisResponse computeAnalysis(String userId, Career career) {
        User user = userRepository.findById(userId).orElse(null);
        var snap = phase3QueryService.getEvidenceSnapshot(userId);
        List<SkillGapAnalysisEngine.SkillLevelInput> mappedEvidence = snap.activeSkillEvidence().stream()
                .filter(e -> e.proficiencyLevel() != null)
                .map(e -> new SkillGapAnalysisEngine.SkillLevelInput(
                        e.skillId(),
                        e.skillName(),
                        e.proficiencyLevel(),
                        EvidenceSource.SELF_ASSESSMENT,
                        EvidenceConfidence.MEDIUM,
                        null
                ))
                .toList();
        return skillGapAnalysisEngine.analyze(career, mappedEvidence, user);
    }
}
