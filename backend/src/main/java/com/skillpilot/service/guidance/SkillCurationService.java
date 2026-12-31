package com.skillpilot.service.guidance;

import com.skillpilot.entity.Career;
import com.skillpilot.entity.CareerSkillRequirement;
import com.skillpilot.entity.Skill;
import com.skillpilot.entity.SkillCategory;
import com.skillpilot.entity.guidance.StagedCareerSkillRequirement;
import com.skillpilot.entity.guidance.StagedSkillProposal;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.CareerSkillRequirementRepository;
import com.skillpilot.repository.SkillCategoryRepository;
import com.skillpilot.repository.SkillRepository;
import com.skillpilot.repository.guidance.StagedCareerSkillRequirementRepository;
import com.skillpilot.repository.guidance.StagedSkillProposalRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Phase 4 V46: Independent Skill & Career-Skill Requirement Curation Service.
 *
 * SAFETY:
 * - Approving a skill proposal NEVER approves career-skill requirements using that skill.
 * - Approving a career NEVER approves pending/rejected skill requirements.
 * - Pending and rejected proposals NEVER influence Phase 4 Readiness calculations.
 * - Promotion into authoritative `skills` or `career_skill_requirements` occurs ONLY
 *   via explicit admin promotion of individually APPROVED proposals.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SkillCurationService {

    private final StagedSkillProposalRepository skillProposalRepo;
    private final StagedCareerSkillRequirementRepository reqProposalRepo;
    private final SkillCategoryRepository skillCategoryRepo;
    private final SkillRepository skillRepo;
    private final CareerRepository careerRepo;
    private final CareerSkillRequirementRepository activeReqRepo;

    @Transactional(readOnly = true)
    public List<StagedSkillProposal> listSkillProposals(String status) {
        if (status != null && !status.isBlank()) {
            return skillProposalRepo.findByReviewStatusOrderByProposedSkillIdAsc(status.trim().toUpperCase(Locale.ROOT));
        }
        return skillProposalRepo.findAllByOrderByProposedSkillIdAsc();
    }

    @Transactional(readOnly = true)
    public List<StagedCareerSkillRequirement> listRequirementProposals(String status, String careerId) {
        List<StagedCareerSkillRequirement> all;
        if (careerId != null && !careerId.isBlank()) {
            all = reqProposalRepo.findByCareerIdOrderBySkillIdAsc(careerId.trim());
            if (status != null && !status.isBlank()) {
                String st = status.trim().toUpperCase(Locale.ROOT);
                return all.stream().filter(r -> st.equalsIgnoreCase(r.getReviewStatus())).toList();
            }
            return all;
        }
        if (status != null && !status.isBlank()) {
            return reqProposalRepo.findByReviewStatusOrderByCareerIdAscSkillIdAsc(status.trim().toUpperCase(Locale.ROOT));
        }
        return reqProposalRepo.findAllByOrderByCareerIdAscSkillIdAsc();
    }

    @Transactional
    public StagedSkillProposal createSkillProposal(
            String proposedSkillId,
            String name,
            String categoryId,
            String definition,
            String relatedSkillIdsJson,
            String sourceProvider,
            String sourceVersion,
            String evidenceJson,
            String rationale
    ) {
        if (proposedSkillId == null || proposedSkillId.isBlank()) {
            throw new BadRequestException("proposedSkillId is required.");
        }
        String normId = proposedSkillId.trim().toLowerCase(Locale.ROOT);
        if (skillRepo.existsById(normId)) {
            throw new BadRequestException("Canonical skill [" + normId + "] already exists in authoritative skills.");
        }
        if (skillProposalRepo.existsByProposedSkillId(normId)) {
            throw new BadRequestException("Skill proposal [" + normId + "] already exists.");
        }
        SkillCategory cat = skillCategoryRepo.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("SkillCategory", "id", categoryId));

        return skillProposalRepo.saveAndFlush(StagedSkillProposal.builder()
                .id("ssp-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .proposedSkillId(normId)
                .name(name.trim())
                .category(cat)
                .definition(definition.trim())
                .relatedSkillIdsJson(relatedSkillIdsJson)
                .sourceProvider(sourceProvider != null && !sourceProvider.isBlank() ? sourceProvider.trim() : "ONET")
                .sourceVersion(sourceVersion != null && !sourceVersion.isBlank() ? sourceVersion.trim() : "31.1")
                .evidenceJson(evidenceJson)
                .rationale(rationale)
                .reviewStatus("PENDING_REVIEW")
                .build());
    }

    @Transactional
    public StagedCareerSkillRequirement createRequirementProposal(
            String careerId,
            String skillId,
            boolean isNewSkillProposal,
            int proposedRequiredLevel,
            boolean proposedIsEssential,
            String sourceProvider,
            String sourceVersion,
            String evidenceJson,
            String rationale
    ) {
        if (careerId == null || careerId.isBlank() || skillId == null || skillId.isBlank()) {
            throw new BadRequestException("careerId and skillId are required.");
        }
        if (proposedRequiredLevel < 1 || proposedRequiredLevel > 5) {
            throw new BadRequestException("proposedRequiredLevel must be between 1 and 5.");
        }
        String normCareer = careerId.trim().toLowerCase(Locale.ROOT);
        String normSkill = skillId.trim().toLowerCase(Locale.ROOT);
        if (reqProposalRepo.existsByCareerIdAndSkillId(normCareer, normSkill)) {
            throw new BadRequestException("Requirement proposal already exists for (" + normCareer + ", " + normSkill + ").");
        }
        if (!skillRepo.existsById(normSkill) && !skillProposalRepo.existsByProposedSkillId(normSkill)) {
            throw new BadRequestException("Skill [" + normSkill + "] exists in neither authoritative skills nor staged_skill_proposals.");
        }

        return reqProposalRepo.saveAndFlush(StagedCareerSkillRequirement.builder()
                .id("scsr-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .careerId(normCareer)
                .skillId(normSkill)
                .isNewSkillProposal(isNewSkillProposal)
                .proposedRequiredLevel(proposedRequiredLevel)
                .proposedIsEssential(proposedIsEssential)
                .sourceProvider(sourceProvider != null && !sourceProvider.isBlank() ? sourceProvider.trim() : "ONET")
                .sourceVersion(sourceVersion != null && !sourceVersion.isBlank() ? sourceVersion.trim() : "31.1")
                .evidenceJson(evidenceJson)
                .rationale(rationale)
                .reviewStatus("PENDING_REVIEW")
                .build());
    }

    @Transactional
    public StagedSkillProposal reviewSkillProposal(String id, String action, String note, String adminEmail) {
        StagedSkillProposal proposal = skillProposalRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("StagedSkillProposal", "id", id));
        String status = normalizeAction(action);
        proposal.setReviewStatus(status);
        if (note != null) proposal.setReviewNote(note.trim());
        proposal.setReviewedBy(requireReviewer(adminEmail));
        proposal.setReviewedAt(LocalDateTime.now());
        log.info("Admin [{}] set skill proposal [{}] -> {}", adminEmail, proposal.getProposedSkillId(), status);
        return skillProposalRepo.saveAndFlush(proposal);
    }

    @Transactional
    public StagedCareerSkillRequirement reviewRequirementProposal(
            String id,
            String action,
            Integer editedLevel,
            Boolean editedIsEssential,
            String note,
            String adminEmail
    ) {
        StagedCareerSkillRequirement req = reqProposalRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("StagedCareerSkillRequirement", "id", id));
        String status = normalizeAction(action);
        if (editedLevel != null) {
            if (editedLevel < 1 || editedLevel > 5) {
                throw new BadRequestException("editedLevel must be between 1 and 5.");
            }
            req.setProposedRequiredLevel(editedLevel);
        }
        if (editedIsEssential != null) {
            req.setProposedIsEssential(editedIsEssential);
        }
        req.setReviewStatus(status);
        if (note != null) req.setReviewNote(note.trim());
        req.setReviewedBy(requireReviewer(adminEmail));
        req.setReviewedAt(LocalDateTime.now());
        log.info("Admin [{}] set requirement proposal [{}: {}] -> {}", adminEmail, req.getCareerId(), req.getSkillId(), status);
        return reqProposalRepo.saveAndFlush(req);
    }

    @Transactional
    public Map<String, Object> promoteApprovedProposals(List<String> skillProposalIds, List<String> requirementProposalIds) {
        int skillsPromoted = 0;
        int reqsPromoted = 0;
        LocalDateTime now = LocalDateTime.now();

        if (skillProposalIds != null) {
            for (String pid : skillProposalIds) {
                StagedSkillProposal sp = skillProposalRepo.findById(pid)
                        .orElseThrow(() -> new ResourceNotFoundException("StagedSkillProposal", "id", pid));
                if (!"APPROVED".equalsIgnoreCase(sp.getReviewStatus())) {
                    throw new BadRequestException("Skill proposal [" + sp.getProposedSkillId() + "] is not APPROVED.");
                }
                if (sp.getPublishedAt() != null || skillRepo.existsById(sp.getProposedSkillId())) {
                    continue;
                }
                skillRepo.saveAndFlush(Skill.builder()
                        .id(sp.getProposedSkillId())
                        .name(sp.getName())
                        .category(sp.getCategory())
                        .description(sp.getDefinition())
                        .isActive(true)
                        .build());
                sp.setPublishedAt(now);
                skillProposalRepo.saveAndFlush(sp);
                skillsPromoted++;
            }
        }

        if (requirementProposalIds != null) {
            for (String rid : requirementProposalIds) {
                StagedCareerSkillRequirement sr = reqProposalRepo.findById(rid)
                        .orElseThrow(() -> new ResourceNotFoundException("StagedCareerSkillRequirement", "id", rid));
                if (!"APPROVED".equalsIgnoreCase(sr.getReviewStatus())) {
                    throw new BadRequestException("Requirement proposal [" + sr.getCareerId() + ", " + sr.getSkillId() + "] is not APPROVED.");
                }
                if (sr.getPublishedAt() != null) {
                    continue;
                }
                Career career = careerRepo.findById(sr.getCareerId())
                        .orElseThrow(() -> new BadRequestException("Cannot promote requirement: career [" + sr.getCareerId() + "] is not yet published in careers."));
                Skill skill = skillRepo.findById(sr.getSkillId())
                        .orElseThrow(() -> new BadRequestException("Cannot promote requirement: skill [" + sr.getSkillId() + "] is not yet in authoritative skills."));
                if (activeReqRepo.findByCareerIdAndSkillId(career.getId(), skill.getId()).isEmpty()) {
                    activeReqRepo.saveAndFlush(CareerSkillRequirement.builder()
                            .id(UUID.randomUUID().toString())
                            .career(career)
                            .skill(skill)
                            .requiredLevel(sr.getProposedRequiredLevel())
                            .isEssential(Boolean.TRUE.equals(sr.getProposedIsEssential()))
                            .build());
                    reqsPromoted++;
                }
                sr.setPublishedAt(now);
                reqProposalRepo.saveAndFlush(sr);
            }
        }

        return Map.of("skillsPromoted", skillsPromoted, "requirementsPromoted", reqsPromoted);
    }

    private static String normalizeAction(String action) {
        if (action == null || action.isBlank()) {
            throw new BadRequestException("Review action is required (APPROVE or REJECT).");
        }
        return switch (action.trim().toUpperCase(Locale.ROOT)) {
            case "APPROVE" -> "APPROVED";
            case "REJECT" -> "REJECTED";
            default -> throw new BadRequestException("Invalid action: " + action + ". Allowed: APPROVE, REJECT.");
        };
    }

    private static String requireReviewer(String adminEmail) {
        if (adminEmail == null || adminEmail.isBlank()) {
            throw new BadRequestException("Authenticated reviewer identity is required.");
        }
        return adminEmail.trim();
    }
}
