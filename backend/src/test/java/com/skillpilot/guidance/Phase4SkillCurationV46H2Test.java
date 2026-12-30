package com.skillpilot.guidance;

import com.skillpilot.entity.User;
import com.skillpilot.entity.UserRole;
import com.skillpilot.entity.guidance.StagedCareerSkillRequirement;
import com.skillpilot.entity.guidance.StagedSkillProposal;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.repository.CareerSkillRequirementRepository;
import com.skillpilot.repository.SkillRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.repository.guidance.StagedCareerSkillRequirementRepository;
import com.skillpilot.repository.guidance.StagedSkillProposalRepository;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.guidance.SkillCurationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase4SkillCurationV46H2Test {

    @Autowired private MockMvc mockMvc;
    @Autowired private SkillCurationService curationService;
    @Autowired private StagedSkillProposalRepository skillProposalRepo;
    @Autowired private StagedCareerSkillRequirementRepository reqProposalRepo;
    @Autowired private SkillRepository skillRepo;
    @Autowired private CareerSkillRequirementRepository activeReqRepo;
    @Autowired private UserRepository userRepo;
    @Autowired private JdbcTemplate jdbc;

    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM staged_career_skill_requirements WHERE skill_id = 'test-networking-v46'");
        jdbc.update("DELETE FROM staged_skill_proposals WHERE proposed_skill_id = 'test-networking-v46'");
        jdbc.update("DELETE FROM career_skill_requirements WHERE skill_id = 'test-networking-v46'");
        jdbc.update("DELETE FROM skills WHERE id = 'test-networking-v46'");
        jdbc.update("DELETE FROM users WHERE id LIKE 'v46test-%'");
    }

    private SecurityUser persistedUser(String prefix, UserRole role) {
        String uid = prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
        return new SecurityUser(userRepo.saveAndFlush(User.builder()
                .id(uid).email(uid + "@skillpilot.test").name("User " + uid)
                .passwordHash("hash").role(role).isActive(true).build()));
    }

    @Test
    void independentSkillAndRequirementApprovalPromotionAndRbac() throws Exception {
        long baselineSkills = skillRepo.count();
        long baselineReqs = activeReqRepo.count();

        SecurityUser student = persistedUser("v46test-stu", UserRole.STUDENT);
        SecurityUser admin = persistedUser("v46test-adm", UserRole.ADMIN);

        // RBAC check
        mockMvc.perform(get("/api/admin/ingestion/curation/skills"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/ingestion/curation/skills").with(user(student)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/ingestion/curation/skills").with(user(admin)))
                .andExpect(status().isOk());

        // Create proposed skill & requirement (both PENDING_REVIEW)
        StagedSkillProposal sp = curationService.createSkillProposal(
                "test-networking-v46", "Test Networking V46", "cat-cloud-platforms",
                "TCP/IP, subnetting, DNS, routing and switching.", "[\"network-security\"]",
                "ONET", "31.1", "{\"knowledge\":\"Telecommunications\"}", "Required by network roles.");
        StagedCareerSkillRequirement sr = curationService.createRequirementProposal(
                "software-engineer", "test-networking-v46", true, 3, false,
                "ONET", "31.1", "{\"sw\":\"BGP\"}", "Suggested optional requirement.");

        // Duplicate prevention
        assertThatThrownBy(() -> curationService.createSkillProposal(
                "test-networking-v46", "Dup", "cat-cloud-platforms", "Dup", null, "ONET", "31.1", null, null))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> curationService.createRequirementProposal(
                "software-engineer", "test-networking-v46", true, 4, true, "ONET", "31.1", null, null))
                .isInstanceOf(BadRequestException.class);

        // Pending proposals NEVER influence authoritative tables or promote
        assertThat(skillRepo.count()).isEqualTo(baselineSkills);
        assertThat(activeReqRepo.count()).isEqualTo(baselineReqs);
        assertThatThrownBy(() -> curationService.promoteApprovedProposals(List.of(sp.getId()), List.of()))
                .isInstanceOf(BadRequestException.class);

        // Approving skill proposal does NOT approve requirement proposal
        StagedSkillProposal approvedSp = curationService.reviewSkillProposal(
                sp.getId(), "APPROVE", "Validated taxonomy addition", admin.getUsername());
        assertThat(approvedSp.getReviewStatus()).isEqualTo("APPROVED");
        assertThat(approvedSp.getReviewedBy()).isEqualTo(admin.getUsername());
        assertThat(approvedSp.getReviewedAt()).isNotNull();
        assertThat(reqProposalRepo.findById(sr.getId()).orElseThrow().getReviewStatus()).isEqualTo("PENDING_REVIEW");

        // Promote approved skill only
        var skillPromo = curationService.promoteApprovedProposals(List.of(sp.getId()), List.of());
        assertThat(skillPromo.get("skillsPromoted")).isEqualTo(1);
        assertThat(skillRepo.existsById("test-networking-v46")).isTrue();
        // Still cannot promote pending requirement
        assertThatThrownBy(() -> curationService.promoteApprovedProposals(List.of(), List.of(sr.getId())))
                .isInstanceOf(BadRequestException.class);
        assertThat(activeReqRepo.count()).isEqualTo(baselineReqs);

        // Reject requirement -> still cannot promote
        StagedCareerSkillRequirement rejectedSr = curationService.reviewRequirementProposal(
                sr.getId(), "REJECT", null, null, "Not core for SWE", admin.getUsername());
        assertThat(rejectedSr.getReviewStatus()).isEqualTo("REJECTED");
        assertThatThrownBy(() -> curationService.promoteApprovedProposals(List.of(), List.of(sr.getId())))
                .isInstanceOf(BadRequestException.class);

        // Edit & approve requirement -> promote succeeds with edited values
        curationService.reviewRequirementProposal(
                sr.getId(), "APPROVE", 4, true, "Approved after revision", admin.getUsername());
        var reqPromo = curationService.promoteApprovedProposals(List.of(), List.of(sr.getId()));
        assertThat(reqPromo.get("requirementsPromoted")).isEqualTo(1);

        var activeReq = activeReqRepo.findByCareerIdAndSkillId("software-engineer", "test-networking-v46").orElseThrow();
        assertThat(activeReq.getRequiredLevel()).isEqualTo(4);
        assertThat(activeReq.getIsEssential()).isTrue();

        // Idempotent re-promote creates zero duplicates
        var rePromo = curationService.promoteApprovedProposals(List.of(sp.getId()), List.of(sr.getId()));
        assertThat(rePromo.get("skillsPromoted")).isEqualTo(0);
        assertThat(rePromo.get("requirementsPromoted")).isEqualTo(0);
    }
}
