package com.skillpilot;

import com.skillpilot.entity.Skill;
import com.skillpilot.entity.SkillPrerequisite;
import com.skillpilot.entity.User;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.repository.SkillPrerequisiteRepository;
import com.skillpilot.repository.SkillRepository;
import com.skillpilot.service.AdminAuditService;
import com.skillpilot.service.SkillDependencyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SkillDependencyServiceTest {

    @Mock
    private SkillPrerequisiteRepository prerequisiteRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private AdminAuditService auditService;

    private SkillDependencyService dependencyService;

    private Skill skillA;
    private Skill skillB;
    private Skill skillC;
    private User admin;

    @BeforeEach
    void setUp() {
        dependencyService = new SkillDependencyService(prerequisiteRepository, skillRepository, auditService);

        skillA = Skill.builder().id("skill-a").name("Skill A").isActive(true).build();
        skillB = Skill.builder().id("skill-b").name("Skill B").isActive(true).build();
        skillC = Skill.builder().id("skill-c").name("Skill C").isActive(true).build();

        admin = User.builder().id("admin-1").email("admin@skillpilot.io").build();
    }

    @Test
    @DisplayName("Should prevent self-referencing prerequisite")
    void testPreventSelfReference() {
        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                dependencyService.addPrerequisite("skill-a", "skill-a", 1, admin, "127.0.0.1")
        );

        assertTrue(ex.getMessage().contains("cannot be a prerequisite of itself"));
    }

    @Test
    @DisplayName("Should detect and reject cycle (A -> B, B -> A)")
    void testDetectDirectCycle() {
        when(skillRepository.findById("skill-a")).thenReturn(Optional.of(skillA));
        when(skillRepository.findById("skill-b")).thenReturn(Optional.of(skillB));

        // Existing: skill-a already depends on skill-b
        SkillPrerequisite existing = SkillPrerequisite.builder()
                .id("p-1")
                .skill(skillA)
                .prerequisiteSkill(skillB)
                .isActive(true)
                .build();
        when(prerequisiteRepository.findBySkillIdAndPrerequisiteSkillId("skill-b", "skill-a"))
                .thenReturn(Optional.empty());
        when(prerequisiteRepository.findBySkillIdAndIsActiveTrueOrderByPriorityOrderAsc("skill-a"))
                .thenReturn(List.of(existing));

        // Attempt: add skill-a as prerequisite of skill-b (so B -> A, which forms B -> A -> B)
        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                dependencyService.addPrerequisite("skill-b", "skill-a", 1, admin, "127.0.0.1")
        );

        assertTrue(ex.getMessage().contains("Cycle detected"));
    }

    @Test
    @DisplayName("Should successfully add valid non-cyclic prerequisite")
    void testAddValidPrerequisite() {
        when(skillRepository.findById("skill-b")).thenReturn(Optional.of(skillB));
        when(skillRepository.findById("skill-a")).thenReturn(Optional.of(skillA));
        when(prerequisiteRepository.findBySkillIdAndPrerequisiteSkillId("skill-b", "skill-a"))
                .thenReturn(Optional.empty());
        when(prerequisiteRepository.findBySkillIdAndIsActiveTrueOrderByPriorityOrderAsc("skill-a"))
                .thenReturn(Collections.emptyList());
        when(prerequisiteRepository.save(any(SkillPrerequisite.class))).thenAnswer(i -> i.getArgument(0));

        SkillPrerequisite result = dependencyService.addPrerequisite("skill-b", "skill-a", 1, admin, "127.0.0.1");

        assertNotNull(result);
        assertEquals(skillB, result.getSkill());
        assertEquals(skillA, result.getPrerequisiteSkill());
        verify(auditService, times(1)).record(
                eq("admin-1"), eq("admin@skillpilot.io"), eq("SKILL_PREREQUISITE_ADD"),
                eq("SKILL_PREREQUISITE"), anyString(), anyString(), anyString(), eq("SUCCESS"), eq("127.0.0.1")
        );
    }
}
