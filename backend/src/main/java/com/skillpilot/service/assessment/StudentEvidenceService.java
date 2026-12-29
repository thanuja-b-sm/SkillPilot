package com.skillpilot.service.assessment;

import com.skillpilot.entity.Skill;
import com.skillpilot.entity.User;
import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.entity.assessment.StudentSkillEvidence;
import com.skillpilot.entity.assessment.StudentSkillEvidenceAudit;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.SkillRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.repository.assessment.StudentSkillEvidenceAuditRepository;
import com.skillpilot.repository.assessment.StudentSkillEvidenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Phase 3 Stage 3.B: Orthogonal Level 3 Student Skill Evidence service.
 *
 * - Completely isolated from legacy user_skills (ZERO writes to user_skills).
 * - Keeps proficiency_level (NULL or 0..5), evidence_source (categorical), and
 *   verification_status strictly orthogonal.
 * - New evidence always starts UNVERIFIED; substantive student edits reset to UNVERIFIED.
 * - Admin verification requires mandatory rationale and records authenticated actorId.
 * - Soft-archive only (never hard-deletes).
 */
@Service
@RequiredArgsConstructor
public class StudentEvidenceService {

    private final StudentSkillEvidenceRepository evidenceRepo;
    private final StudentSkillEvidenceAuditRepository auditRepo;
    private final UserRepository userRepo;
    private final SkillRepository skillRepo;

    public record EvidenceSummaryItem(
            String skillId,
            String skillName,
            int totalRecords,
            int verifiedCount,
            int partiallyVerifiedCount,
            int unverifiedCount,
            List<Integer> observedProficiencyLevels,
            boolean hasUnassessedRecord
    ) {}

    @Transactional
    public StudentSkillEvidence create(
            String userId,
            String skillId,
            Integer proficiencyLevel,
            AssessmentEnums.SkillEvidenceSource source,
            String title,
            String description,
            String artifactUrl,
            String issuer,
            LocalDate evidenceDate) {

        validateProficiency(proficiencyLevel);
        String cleanUrl = validateOptionalUrl(artifactUrl);
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        Skill skill = skillRepo.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found: " + skillId));

        StudentSkillEvidence saved = evidenceRepo.saveAndFlush(StudentSkillEvidence.builder()
                .id(newId("evd"))
                .user(user)
                .skill(skill)
                .proficiencyLevel(proficiencyLevel)
                .evidenceSource(source)
                .verificationStatus(AssessmentEnums.VerificationStatus.UNVERIFIED)
                .title(title.trim())
                .description(blankToNull(description))
                .artifactUrl(cleanUrl)
                .issuer(blankToNull(issuer))
                .evidenceDate(evidenceDate)
                .isArchived(false)
                .build());

        recordAudit(saved, AssessmentEnums.EvidenceAuditAction.CREATED, userId,
                null, AssessmentEnums.VerificationStatus.UNVERIFIED.name(), "Student created evidence record");
        return saved;
    }

    @Transactional
    public StudentSkillEvidence update(
            String userId,
            String evidenceId,
            Integer proficiencyLevel,
            AssessmentEnums.SkillEvidenceSource source,
            String title,
            String description,
            String artifactUrl,
            String issuer,
            LocalDate evidenceDate) {

        validateProficiency(proficiencyLevel);
        String cleanUrl = validateOptionalUrl(artifactUrl);
        StudentSkillEvidence ev = evidenceRepo.findByIdAndUserId(evidenceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill evidence not found: " + evidenceId));
        if (Boolean.TRUE.equals(ev.getIsArchived())) {
            throw new IllegalStateException("Archived evidence cannot be edited.");
        }

        boolean substantiveChanged = !Objects.equals(ev.getProficiencyLevel(), proficiencyLevel)
                || ev.getEvidenceSource() != source
                || !Objects.equals(ev.getArtifactUrl(), cleanUrl)
                || !Objects.equals(ev.getIssuer(), blankToNull(issuer))
                || !Objects.equals(ev.getTitle(), title.trim());

        String prevStatus = ev.getVerificationStatus().name();
        ev.setProficiencyLevel(proficiencyLevel);
        ev.setEvidenceSource(source);
        ev.setTitle(title.trim());
        ev.setDescription(blankToNull(description));
        ev.setArtifactUrl(cleanUrl);
        ev.setIssuer(blankToNull(issuer));
        ev.setEvidenceDate(evidenceDate);

        if (substantiveChanged && ev.getVerificationStatus() != AssessmentEnums.VerificationStatus.UNVERIFIED) {
            ev.setVerificationStatus(AssessmentEnums.VerificationStatus.UNVERIFIED);
            ev.setVerifiedBy(null);
            ev.setVerifiedAt(null);
            ev.setVerificationRationale("Reset to UNVERIFIED after substantive student edit.");
        }

        StudentSkillEvidence saved = evidenceRepo.saveAndFlush(ev);
        recordAudit(saved, AssessmentEnums.EvidenceAuditAction.UPDATED, userId,
                prevStatus, saved.getVerificationStatus().name(),
                substantiveChanged ? "Substantive fields updated by student" : "Metadata updated by student");
        return saved;
    }

    @Transactional
    public StudentSkillEvidence archive(String userId, String evidenceId) {
        StudentSkillEvidence ev = evidenceRepo.findByIdAndUserId(evidenceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill evidence not found: " + evidenceId));
        if (Boolean.TRUE.equals(ev.getIsArchived())) {
            throw new IllegalStateException("Evidence is already archived.");
        }
        String prev = ev.getVerificationStatus().name();
        ev.setIsArchived(true);
        StudentSkillEvidence saved = evidenceRepo.saveAndFlush(ev);
        recordAudit(saved, AssessmentEnums.EvidenceAuditAction.ARCHIVED, userId,
                prev, prev, "Soft-archived by student");
        return saved;
    }

    @Transactional
    public StudentSkillEvidence verifyByAdmin(
            String evidenceId,
            AssessmentEnums.VerificationStatus newStatus,
            String rationale,
            String adminActorId) {

        if (rationale == null || rationale.trim().isEmpty()) {
            throw new IllegalArgumentException("Verification rationale is required.");
        }
        StudentSkillEvidence ev = evidenceRepo.findById(evidenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill evidence not found: " + evidenceId));
        if (Boolean.TRUE.equals(ev.getIsArchived())) {
            throw new IllegalStateException("Cannot verify an archived evidence record.");
        }

        String prev = ev.getVerificationStatus().name();
        ev.setVerificationStatus(newStatus);
        ev.setVerifiedBy(adminActorId);
        ev.setVerifiedAt(LocalDateTime.now());
        ev.setVerificationRationale(rationale.trim());
        StudentSkillEvidence saved = evidenceRepo.saveAndFlush(ev);

        recordAudit(saved, AssessmentEnums.EvidenceAuditAction.VERIFICATION_CHANGED, adminActorId,
                prev, newStatus.name(), rationale.trim());
        return saved;
    }

    @Transactional(readOnly = true)
    public Page<StudentSkillEvidence> listForUser(
            String userId, String skillId,
            AssessmentEnums.SkillEvidenceSource source,
            AssessmentEnums.VerificationStatus status,
            Pageable pageable) {
        return evidenceRepo.findActiveForUser(userId, blankToNull(skillId), source, status, pageable);
    }

    @Transactional(readOnly = true)
    public Page<StudentSkillEvidence> listForAdmin(
            String skillId,
            AssessmentEnums.SkillEvidenceSource source,
            AssessmentEnums.VerificationStatus status,
            Pageable pageable) {
        return evidenceRepo.findActiveForAdmin(blankToNull(skillId), source, status, pageable);
    }

    @Transactional(readOnly = true)
    public StudentSkillEvidence getOwned(String userId, String evidenceId) {
        return evidenceRepo.findByIdAndUserId(evidenceId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill evidence not found: " + evidenceId));
    }

    @Transactional(readOnly = true)
    public List<StudentSkillEvidenceAudit> getAuditHistory(String evidenceId) {
        return auditRepo.findByEvidenceIdOrderByCreatedAtDesc(evidenceId);
    }

    @Transactional(readOnly = true)
    public List<EvidenceSummaryItem> summarizeForUser(String userId) {
        List<StudentSkillEvidence> rows = evidenceRepo.findByUserIdAndIsArchivedFalseOrderByUpdatedAtDesc(userId);
        Map<String, List<StudentSkillEvidence>> grouped = new LinkedHashMap<>();
        for (StudentSkillEvidence r : rows) {
            grouped.computeIfAbsent(r.getSkill().getId(), k -> new ArrayList<>()).add(r);
        }
        List<EvidenceSummaryItem> out = new ArrayList<>();
        for (var entry : grouped.entrySet()) {
            List<StudentSkillEvidence> list = entry.getValue();
            int ver = 0, part = 0, unv = 0;
            boolean hasNull = false;
            List<Integer> levels = new ArrayList<>();
            for (StudentSkillEvidence e : list) {
                switch (e.getVerificationStatus()) {
                    case VERIFIED -> ver++;
                    case PARTIALLY_VERIFIED -> part++;
                    case UNVERIFIED -> unv++;
                }
                if (e.getProficiencyLevel() == null) {
                    hasNull = true;
                } else {
                    levels.add(e.getProficiencyLevel());
                }
            }
            Collections.sort(levels);
            out.add(new EvidenceSummaryItem(
                    entry.getKey(),
                    list.get(0).getSkill().getName(),
                    list.size(), ver, part, unv, levels, hasNull));
        }
        return out;
    }

    static void validateProficiency(Integer level) {
        if (level != null && (level < 0 || level > 5)) {
            throw new IllegalArgumentException("proficiencyLevel must be null (UNASSESSED) or an integer between 0 and 5.");
        }
    }

    static String validateOptionalUrl(String url) {
        String clean = blankToNull(url);
        if (clean == null) return null;
        if (clean.length() > 500) {
            throw new IllegalArgumentException("artifactUrl must be <= 500 characters.");
        }
        try {
            URI uri = URI.create(clean);
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null || uri.getHost().isBlank()) {
                throw new IllegalArgumentException("artifactUrl must be a valid http:// or https:// URL.");
            }
            return clean;
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("artifactUrl must be a valid http:// or https:// URL.");
        }
    }

    private void recordAudit(StudentSkillEvidence ev, AssessmentEnums.EvidenceAuditAction action,
                             String actorId, String prev, String next, String rationale) {
        auditRepo.saveAndFlush(StudentSkillEvidenceAudit.builder()
                .id(newId("evda"))
                .evidence(ev)
                .actionType(action)
                .actorId(actorId)
                .previousStatus(prev)
                .newStatus(next)
                .rationale(rationale)
                .build());
    }

    private static String blankToNull(String s) {
        return (s == null || s.trim().isEmpty()) ? null : s.trim();
    }

    private static String newId(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
    }
}
