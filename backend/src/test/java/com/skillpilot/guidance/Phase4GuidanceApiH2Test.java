package com.skillpilot.guidance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserRole;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.repository.UserSkillRepository;
import com.skillpilot.repository.assessment.StudentInterestProfileRepository;
import com.skillpilot.repository.assessment.StudentSkillEvidenceRepository;
import com.skillpilot.repository.guidance.Phase4GuidanceEvaluationRepository;
import com.skillpilot.security.SecurityUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase4GuidanceApiH2Test {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepo;
    @Autowired private UserSkillRepository legacyUserSkillRepo;
    @Autowired private StudentInterestProfileRepository interestRepo;
    @Autowired private StudentSkillEvidenceRepository evidenceRepo;
    @Autowired private Phase4GuidanceEvaluationRepository evalRepo;
    @Autowired private JdbcTemplate jdbc;

    private final List<String> createdUserIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        for (String uid : createdUserIds) {
            jdbc.update("DELETE FROM phase4_guidance_evaluations WHERE user_id = ?", uid);
            jdbc.update("DELETE FROM users WHERE id = ?", uid);
        }
        createdUserIds.clear();
        jdbc.update("DELETE FROM phase4_scoring_configurations WHERE config_version <> 'phase4-v1.0'");
        jdbc.update("UPDATE phase4_scoring_configurations SET is_active = TRUE, status = 'ACTIVE' WHERE config_version = 'phase4-v1.0'");
    }

    private SecurityUser createUser(String prefix, UserRole role) {
        String uid = prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
        User u = userRepo.saveAndFlush(User.builder()
                .id(uid).email(uid + "@skillpilot.test").name("User " + uid)
                .passwordHash("hashed").role(role).isActive(true)
                .majorFieldOfStudy("Computer Science").degreeLevel("Bachelor's").build());
        createdUserIds.add(uid);
        return new SecurityUser(u);
    }

    @Test
    void evaluateHistoryOwnershipNoBlendedScoreAndZeroSideEffects() throws Exception {
        SecurityUser studentA = createUser("p4a", UserRole.STUDENT);
        SecurityUser studentB = createUser("p4b", UserRole.STUDENT);
        SecurityUser admin = createUser("p4adm", UserRole.ADMIN);

        long legacyBefore = legacyUserSkillRepo.count();
        long interestBefore = interestRepo.count();
        long evidenceBefore = evidenceRepo.count();

        // Anonymous blocked -> 401
        mockMvc.perform(get("/api/v2/guidance/careers")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v2/guidance/evaluate")).andExpect(status().isUnauthorized());

        // Student forbidden on admin endpoints -> 403
        mockMvc.perform(get("/api/admin/guidance/configs").with(user(studentA)))
                .andExpect(status().isForbidden());

        // Student A evaluates all active careers
        MvcResult eval1 = mockMvc.perform(post("/api/v2/guidance/evaluate?sortBy=suitability").with(user(studentA)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode list1 = objectMapper.readTree(eval1.getResponse().getContentAsString());
        assertThat(list1.isArray()).isTrue();
        assertThat(list1.size()).isGreaterThanOrEqualTo(10);

        JsonNode first = list1.get(0);
        String careerId = first.get("careerId").asText();
        // Assert NO blended score field exists anywhere
        assertThat(first.has("combinedScore")).isFalse();
        assertThat(first.has("overallScore")).isFalse();
        assertThat(first.has("fitScore")).isFalse();
        assertThat(first.at("/careerReferenceVersions/academicAliasVersion").asText()).isEqualTo("academic-aliases-v1.0");
        assertThat(first.at("/careerReferenceVersions/snapshotChecksumValid").asBoolean()).isTrue();

        // Student B does NOT see Student A's evaluations
        mockMvc.perform(get("/api/v2/guidance/careers/" + careerId).with(user(studentB)))
                .andExpect(status().isNotFound());

        // Re-evaluate Student A -> creates new history row, preserves old row as isCurrent=false
        mockMvc.perform(post("/api/v2/guidance/evaluate?sortBy=readiness").with(user(studentA)))
                .andExpect(status().isOk());

        MvcResult histRes = mockMvc.perform(get("/api/v2/guidance/careers/" + careerId + "/history").with(user(studentA)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode hist = objectMapper.readTree(histRes.getResponse().getContentAsString());
        assertThat(hist.size()).isEqualTo(2);
        assertThat(hist.get(0).get("isCurrent").asBoolean()).isTrue();
        assertThat(hist.get(1).get("isCurrent").asBoolean()).isFalse();

        // Admin lists configs and publishes a new immutable config version
        mockMvc.perform(get("/api/admin/guidance/configs").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].configVersion").value("phase4-v1.0"));

        mockMvc.perform(post("/api/admin/guidance/configs")
                        .with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"configVersion\":\"phase4-v1.1\",\"riasecWeight\":0.500,\"workValuesWeight\":0.250,\"academicWeight\":0.250,"
                                + "\"riasecWeightFloor\":20.00,\"elevationWarningSpreadThreshold\":10.00,\"essentialSkillMultiplier\":1.50,"
                                + "\"rationale\":\"Test publish\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.configVersion").value("phase4-v1.1"))
                .andExpect(jsonPath("$.isActive").value(true));

        // Zero writes to Phase 3 or legacy tables
        assertThat(legacyUserSkillRepo.count()).isEqualTo(legacyBefore);
        assertThat(interestRepo.count()).isEqualTo(interestBefore);
        assertThat(evidenceRepo.count()).isEqualTo(evidenceBefore);
    }
}
