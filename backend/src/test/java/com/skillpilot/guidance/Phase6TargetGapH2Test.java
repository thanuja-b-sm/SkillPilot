package com.skillpilot.guidance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserRole;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.UserRepository;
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
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase6TargetGapH2Test {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepo;
    @Autowired private CareerRepository careerRepo;
    @Autowired private JdbcTemplate jdbc;

    private final List<String> createdUserIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        for (String uid : createdUserIds) {
            jdbc.update("DELETE FROM user_target_career_history WHERE user_id = ?", uid);
            jdbc.update("DELETE FROM user_target_careers WHERE user_id = ?", uid);
            jdbc.update("DELETE FROM phase4_guidance_evaluations WHERE user_id = ?", uid);
            jdbc.update("DELETE FROM student_skill_evidence_audit WHERE actor_id = ?", uid);
            jdbc.update("DELETE FROM student_skill_evidence WHERE user_id = ?", uid);
            jdbc.update("DELETE FROM users WHERE id = ?", uid);
        }
        createdUserIds.clear();
    }

    private User newStudent(String suffix) {
        String id = UUID.randomUUID().toString();
        User u = userRepo.saveAndFlush(User.builder()
                .id(id)
                .name("Phase6 Student " + suffix)
                .email("p6-" + suffix + "-" + id.substring(0, 8) + "@skillpilot.test")
                .passwordHash("hash")
                .role(UserRole.STUDENT)
                .majorFieldOfStudy("Computer Science")
                .build());
        createdUserIds.add(id);
        return u;
    }

    @Test
    void targetProvenanceHistoryOwnershipAndReadOnlyGapSnapshot() throws Exception {
        User s1 = newStudent("s1");
        User s2 = newStudent("s2");
        List<Career> activeCareers = careerRepo.findByIsActiveTrue();
        assertThat(activeCareers.size()).isGreaterThanOrEqualTo(2);
        String c1 = activeCareers.get(0).getId();
        String c2 = activeCareers.get(1).getId();

        // 1. Evaluate s1 across active careers
        MvcResult evalRes = mockMvc.perform(post("/api/v2/guidance/evaluate")
                        .with(user(new SecurityUser(s1))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode evalArr = objectMapper.readTree(evalRes.getResponse().getContentAsString());
        String evalIdForC1 = null;
        for (JsonNode n : evalArr) {
            if (c1.equals(n.get("careerId").asText())) {
                evalIdForC1 = n.get("evaluationId").asText();
                break;
            }
        }
        assertThat(evalIdForC1).isNotBlank();

        // 2. Reject cross-user sourceEvaluationId
        mockMvc.perform(put("/api/user/target-career")
                        .with(user(new SecurityUser(s2)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "careerId", c1,
                                "selectionSource", "GUIDANCE_V2",
                                "sourceEvaluationId", evalIdForC1
                        ))))
                .andExpect(status().isForbidden());

        // 3. Reject mismatched careerId vs evaluationId
        mockMvc.perform(put("/api/user/target-career")
                        .with(user(new SecurityUser(s1)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "careerId", c2,
                                "selectionSource", "GUIDANCE_V2",
                                "sourceEvaluationId", evalIdForC1
                        ))))
                .andExpect(status().isBadRequest());

        // 4. Set c1 target with valid provenance
        mockMvc.perform(put("/api/user/target-career")
                        .with(user(new SecurityUser(s1)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "careerId", c1,
                                "selectionSource", "GUIDANCE_V2",
                                "sourceEvaluationId", evalIdForC1
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.careerId").value(c1))
                .andExpect(jsonPath("$.selectionSource").value("GUIDANCE_V2"))
                .andExpect(jsonPath("$.sourceEvaluationId").value(evalIdForC1));

        // 5. Gap snapshot GET is read-only and NOT stale immediately after evaluation
        int beforeCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM phase4_guidance_evaluations WHERE user_id = ?", Integer.class, s1.getId());
        mockMvc.perform(get("/api/v2/guidance/target/gap")
                        .with(user(new SecurityUser(s1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.careerId").value(c1))
                .andExpect(jsonPath("$.hasEvaluation").value(true))
                .andExpect(jsonPath("$.isStale").value(false))
                .andExpect(jsonPath("$.evaluationId").value(evalIdForC1));
        int afterCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM phase4_guidance_evaluations WHERE user_id = ?", Integer.class, s1.getId());
        assertThat(afterCount).isEqualTo(beforeCount);

        // 6. Changing student major marks snapshot stale without mutating evaluation
        jdbc.update("UPDATE users SET major_field_of_study = ? WHERE id = ?", "Mechanical Engineering", s1.getId());
        mockMvc.perform(get("/api/v2/guidance/target/gap")
                        .with(user(new SecurityUser(s1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isStale").value(true))
                .andExpect(jsonPath("$.staleReason").value("INPUTS_CHANGED_SINCE_EVALUATION"));

        // 7. Replace target c1 -> c2 and verify history captures c1
        mockMvc.perform(put("/api/user/target-career")
                        .with(user(new SecurityUser(s1)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "careerId", c2,
                                "selectionSource", "MANUAL_CATALOGUE"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.careerId").value(c2));

        mockMvc.perform(get("/api/user/target-career/history")
                        .with(user(new SecurityUser(s1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].careerId").value(c1))
                .andExpect(jsonPath("$[0].selectionSource").value("GUIDANCE_V2"));
    }
}
