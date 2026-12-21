package com.skillpilot.service;

import com.skillpilot.entity.Skill;
import com.skillpilot.entity.SkillPrerequisite;
import com.skillpilot.entity.User;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.SkillPrerequisiteRepository;
import com.skillpilot.repository.SkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class SkillDependencyService {

    private final SkillPrerequisiteRepository prerequisiteRepository;
    private final SkillRepository skillRepository;
    private final AdminAuditService auditService;

    @Transactional(readOnly = true)
    public List<SkillPrerequisite> getAllPrerequisites() {
        return prerequisiteRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<SkillPrerequisite> getPrerequisitesForSkill(String skillId) {
        return prerequisiteRepository.findBySkillIdAndIsActiveTrueOrderByPriorityOrderAsc(skillId);
    }

    @Transactional(readOnly = true)
    public List<SkillPrerequisite> getDownstreamDependents(String prerequisiteSkillId) {
        return prerequisiteRepository.findByPrerequisiteSkillIdAndIsActiveTrue(prerequisiteSkillId);
    }

    @Transactional
    public SkillPrerequisite addPrerequisite(
            String skillId,
            String prerequisiteSkillId,
            Integer priorityOrder,
            User admin,
            String clientIp
    ) {
        // 1. Validation: No self-reference
        if (skillId.equalsIgnoreCase(prerequisiteSkillId)) {
            throw new BadRequestException("Self-reference invalid: A skill cannot be a prerequisite of itself.");
        }

        // 2. Referenced skills must exist
        Skill skill = skillRepository.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill", "id", skillId));
        Skill prereqSkill = skillRepository.findById(prerequisiteSkillId)
                .orElseThrow(() -> new ResourceNotFoundException("Prerequisite Skill", "id", prerequisiteSkillId));

        // 3. No duplicate relationship
        Optional<SkillPrerequisite> existing = prerequisiteRepository.findBySkillIdAndPrerequisiteSkillId(skillId, prerequisiteSkillId);
        if (existing.isPresent()) {
            SkillPrerequisite ep = existing.get();
            if (Boolean.TRUE.equals(ep.getIsActive())) {
                throw new BadRequestException(String.format(
                        "Prerequisite relationship already exists: '%s' already depends on '%s'.",
                        skill.getName(), prereqSkill.getName()
                ));
            } else {
                // Reactivate
                ep.setIsActive(true);
                ep.setPriorityOrder(priorityOrder != null ? priorityOrder : 1);
                return prerequisiteRepository.save(ep);
            }
        }

        // 4. DAG Cycle Detection:
        // If we add (skill depends on prereq), we must ensure that prereq does NOT already depend on skill directly or transitively.
        // That is, there must not be an existing directed path from prereq to skill.
        if (isReachable(prerequisiteSkillId, skillId)) {
            throw new BadRequestException(String.format(
                    "Cycle detected: '%s' already depends on '%s' directly or transitively. Adding this prerequisite would create a cycle.",
                    prereqSkill.getName(), skill.getName()
            ));
        }

        SkillPrerequisite sp = SkillPrerequisite.builder()
                .id(UUID.randomUUID().toString())
                .skill(skill)
                .prerequisiteSkill(prereqSkill)
                .priorityOrder(priorityOrder != null ? priorityOrder : 1)
                .isActive(true)
                .build();

        SkillPrerequisite saved = prerequisiteRepository.save(sp);

        auditService.record(
                admin != null ? admin.getId() : "system",
                admin != null ? admin.getEmail() : "admin@skillpilot.io",
                "SKILL_PREREQUISITE_ADD",
                "SKILL_PREREQUISITE",
                saved.getId(),
                "None",
                String.format("%s requires %s", skill.getName(), prereqSkill.getName()),
                "SUCCESS",
                clientIp
        );

        return saved;
    }

    @Transactional
    public void removePrerequisite(String prerequisiteId, User admin, String clientIp) {
        SkillPrerequisite sp = prerequisiteRepository.findById(prerequisiteId)
                .orElseThrow(() -> new ResourceNotFoundException("SkillPrerequisite", "id", prerequisiteId));

        String summary = String.format("%s requires %s", sp.getSkill().getName(), sp.getPrerequisiteSkill().getName());
        prerequisiteRepository.delete(sp);

        auditService.record(
                admin != null ? admin.getId() : "system",
                admin != null ? admin.getEmail() : "admin@skillpilot.io",
                "REMOVE_PREREQUISITE",
                "SKILL_PREREQUISITE",
                prerequisiteId,
                summary,
                "DELETED",
                "SUCCESS",
                clientIp
        );
    }

    @Transactional
    public void removePrerequisite(String skillId, String prerequisiteSkillId, User admin, String clientIp) {
        SkillPrerequisite sp = prerequisiteRepository.findBySkillIdAndPrerequisiteSkillId(skillId, prerequisiteSkillId)
                .orElseThrow(() -> new ResourceNotFoundException("SkillPrerequisite relationship not found"));
        removePrerequisite(sp.getId(), admin, clientIp);
    }

    /**
     * Checks if targetSkill is reachable from startSkill following active prerequisite links.
     * (i.e. does startSkill directly or transitively require targetSkill?)
     */
    public boolean isReachable(String startSkillId, String targetSkillId) {
        Set<String> visited = new HashSet<>();
        Queue<String> queue = new LinkedList<>();

        queue.add(startSkillId);
        visited.add(startSkillId);

        while (!queue.isEmpty()) {
            String current = queue.poll();
            List<SkillPrerequisite> prerequisites = prerequisiteRepository.findBySkillIdAndIsActiveTrueOrderByPriorityOrderAsc(current);
            for (SkillPrerequisite sp : prerequisites) {
                String nextId = sp.getPrerequisiteSkill().getId();
                if (nextId.equalsIgnoreCase(targetSkillId)) {
                    return true;
                }
                if (!visited.contains(nextId)) {
                    visited.add(nextId);
                    queue.add(nextId);
                }
            }
        }

        return false;
    }
}
