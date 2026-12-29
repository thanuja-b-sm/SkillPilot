package com.skillpilot.assessment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.Skill;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserRole;
import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.repository.SkillRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.repository.UserSkillRepository;
import com.skillpilot.repository.assessment.StudentInterestProfileRepository;
import com.skillpilot.repository.assessment.StudentSkillEvidenceAuditRepository;
import com.skillpilot.repository.assessment.StudentSkillEvidenceRepository;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.assessment.Phase3StudentProfileQueryService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Full Spring Boot MockMvc H2 integration test for Phase 3 APIs:
 * - Informed consent gate
 * - Level 1 start, idempotency, resume, response upsert, partial NULL vs 0 scoring
 * - Level 2 adaptive recommendation, start, completion preserving L1 history
 * - Level 3 skill evidence CRUD, URL & proficiency validation, edit resets verification, soft-archive
 * - ZERO writes to legacy user_skills table
 * - Ownership isolation and Admin RBAC (401 / 403 / 200) + actor derivation
 * - Phase3StudentProfileQueryService read-only snapshot
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase3AssessmentApiH2Test {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepo;
    @Autowired private SkillRepository skillRepo;
    @Autowired private UserSkillRepository legacyUserSkillRepo;
    @Autowired private StudentInterestProfileRepository profileRepo;
    @Autowired private StudentSkillEvidenceRepository evidenceRepo;
    @Autowired private StudentSkillEvidenceAuditRepository auditRepo;
    @Autowired private Phase3StudentProfileQueryService queryService;
    @Autowired private JdbcTemplate jdbcTemplate;

    private final List<String> createdUserIds = new ArrayList<>();

    @AfterEach
    void cleanupCreatedTestRows() {
        for (String uid : createdUserIds) {
            jdbcTemplate.update(
                    "DELETE FROM student_skill_evidence_audit WHERE evidence_id IN (SELECT id FROM student_skill_evidence WHERE user_id = ?)",
                    uid);
            jdbcTemplate.update("DELETE FROM student_skill_evidence WHERE user_id = ?", uid);
            jdbcTemplate.update("DELETE FROM student_interest_profiles WHERE user_id = ?", uid);
            jdbcTemplate.update(
                    "DELETE FROM pg_assessment_responses WHERE session_id IN (SELECT id FROM pg_assessment_sessions WHERE user_id = ?)",
                    uid);
            jdbcTemplate.update("DELETE FROM pg_assessment_sessions WHERE user_id = ? AND parent_session_id IS NOT NULL", uid);
            jdbcTemplate.update("DELETE FROM pg_assessment_sessions WHERE user_id = ?", uid);
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", uid);
        }
        createdUserIds.clear();
    }

    private SecurityUser createPersistedUser(String prefix, UserRole role) {
        String uid = prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
        User u = userRepo.saveAndFlush(User.builder()
                .id(uid)
                .email(uid + "@skillpilot.test")
                .name("User " + uid)
                .passwordHash("hashed")
                .role(role)
                .isActive(true)
                .build());
        createdUserIds.add(uid);
        return new SecurityUser(u);
    }

    private Skill pickExistingSkill() {
        return skillRepo.findAll().stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Expected at least one seeded skill in H2"));
    }

    @Test
    void fullProgressiveAssessmentLifecycleWithNullVsZeroAndHistoryPreservation() throws Exception {
        SecurityUser student = createPersistedUser("p3s", UserRole.STUDENT);
        SecurityUser other = createPersistedUser("p3o", UserRole.STUDENT);

        // Unauthenticated -> 401
        mockMvc.perform(get("/api/v2/assessment/versions/current"))
                .andExpect(status().isUnauthorized());

        // Start without consent -> 409
        mockMvc.perform(post("/api/v2/assessment/sessions")
                        .with(user(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"level\":\"LEVEL_1\",\"idempotencyKey\":\"k1\"}"))
                .andExpect(status().isConflict());

        // Current version returns sp-discovery-v1 and hasConsented=false
        mockMvc.perform(get("/api/v2/assessment/versions/current").with(user(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versionCode").value("sp-discovery-v1"))
                .andExpect(jsonPath("$.isExploratory").value(true))
                .andExpect(jsonPath("$.hasConsented").value(false));

        // Record explicit consent
        mockMvc.perform(post("/api/v2/assessment/consent").with(user(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasConsented").value(true));

        // Start Level 1 session
        MvcResult startRes = mockMvc.perform(post("/api/v2/assessment/sessions")
                        .with(user(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"level\":\"LEVEL_1\",\"idempotencyKey\":\"idem-l1-1\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.level").value("LEVEL_1"))
                .andExpect(jsonPath("$.totalAssignedCount").value(24))
                .andExpect(jsonPath("$.resumedOrIdempotent").value(false))
                .andReturn();

        JsonNode l1Json = objectMapper.readTree(startRes.getResponse().getContentAsString());
        String l1SessionId = l1Json.get("sessionId").asText();

        // Idempotent replay returns 200 with same sessionId
        mockMvc.perform(post("/api/v2/assessment/sessions")
                        .with(user(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"level\":\"LEVEL_1\",\"idempotencyKey\":\"idem-l1-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").value(l1SessionId))
                .andExpect(jsonPath("$.resumedOrIdempotent").value(true));

        // Ownership isolation: another student cannot read session
        mockMvc.perform(get("/api/v2/assessment/sessions/" + l1SessionId).with(user(other)))
                .andExpect(status().isNotFound());

        // Answer items (V42 scale is 0..4, normalized as (mean / 4.0) * 100):
        // - R: answer all 3 with numericValue=4 (100.00)
        // - I: answer all 3 with numericValue=4 (100.00) -> triggers TOP_DIMENSION_TIE
        // - A: answer only 1 (1/3 -> MUST remain NULL!)
        // - S: answer 0 (0/3 -> MUST remain NULL!)
        // - E: answer all 3 with numericValue=0 (0.00 — distinct from NULL!)
        // - C: answer 2 with numericValue=3 (75.00 — triggers LOW_COVERAGE_DIMENSION exact 2/3)
        // - Work values: answer all with numericValue=3
        int aCount = 0, cCount = 0;
        for (JsonNode item : l1Json.get("items")) {
            String itemId = item.get("itemId").asText();
            String domain = item.get("constructDomain").asText();
            String dim = item.get("dimensionCode").asText();
            int targetVal = -1;

            if ("WORK_VALUE".equals(domain)) {
                targetVal = 3;
            } else {
                switch (dim) {
                    case "R", "I" -> targetVal = 4;
                    case "A" -> { if (aCount++ < 1) targetVal = 2; }
                    case "S" -> { /* 0 answered */ }
                    case "E" -> targetVal = 0; // 0.00 score, NOT null
                    case "C" -> { if (cCount++ < 2) targetVal = 3; }
                }
            }
            if (targetVal < 0) continue;

            String optionId = findOptionIdByValue(item, targetVal);
            mockMvc.perform(put("/api/v2/assessment/sessions/" + l1SessionId + "/responses/" + itemId)
                            .with(user(student))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"optionId\":\"" + optionId + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.numericValue").value(targetVal));
        }

        // Complete Level 1
        MvcResult compRes = mockMvc.perform(post("/api/v2/assessment/sessions/" + l1SessionId + "/complete")
                        .with(user(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.session.status").value("COMPLETED"))
                .andExpect(jsonPath("$.profile.isExploratory").value(true))
                .andExpect(jsonPath("$.profile.isCurrent").value(true))
                .andExpect(jsonPath("$.profile.riasecScores.R").value(100.00))
                .andExpect(jsonPath("$.profile.riasecScores.I").value(100.00))
                .andExpect(jsonPath("$.profile.riasecScores.E").value(0.00))
                .andExpect(jsonPath("$.profile.riasecScores.C").value(75.00))
                .andExpect(jsonPath("$.profile.level2Recommendation.recommended").value(true))
                .andReturn();

        JsonNode compJson = objectMapper.readTree(compRes.getResponse().getContentAsString());
        assertThat(compJson.at("/profile/riasecScores/A").isNull()).isTrue();
        assertThat(compJson.at("/profile/riasecScores/S").isNull()).isTrue();
        String l1ProfileId = compJson.at("/profile/profileId").asText();

        // Start Level 2 session anchored to L1 parent
        MvcResult l2StartRes = mockMvc.perform(post("/api/v2/assessment/sessions")
                        .with(user(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"level\":\"LEVEL_2\",\"parentSessionId\":\"" + l1SessionId + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.level").value("LEVEL_2"))
                .andExpect(jsonPath("$.parentSessionId").value(l1SessionId))
                .andReturn();

        JsonNode l2Json = objectMapper.readTree(l2StartRes.getResponse().getContentAsString());
        String l2SessionId = l2Json.get("sessionId").asText();
        assertThat(l2Json.get("items").size()).isGreaterThanOrEqualTo(2).isLessThanOrEqualTo(12);

        // Before L2 completes, L1 profile MUST still be current
        mockMvc.perform(get("/api/v2/assessment/profile/current").with(user(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileId").value(l1ProfileId));

        // Answer all L2 items and complete L2
        for (JsonNode item : l2Json.get("items")) {
            String itemId = item.get("itemId").asText();
            String optionId = findOptionIdByValue(item, 4);
            mockMvc.perform(put("/api/v2/assessment/sessions/" + l2SessionId + "/responses/" + itemId)
                            .with(user(student))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"optionId\":\"" + optionId + "\"}"))
                    .andExpect(status().isOk());
        }

        MvcResult l2CompRes = mockMvc.perform(post("/api/v2/assessment/sessions/" + l2SessionId + "/complete")
                        .with(user(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.isCurrent").value(true))
                .andReturn();

        String l2ProfileId = objectMapper.readTree(l2CompRes.getResponse().getContentAsString())
                .at("/profile/profileId").asText();
        assertThat(l2ProfileId).isNotEqualTo(l1ProfileId);

        // Historical L1 profile preserved as isCurrent=false
        var history = profileRepo.findByUserIdOrderByCreatedAtDesc(student.getId());
        assertThat(history).hasSize(2);
        assertThat(history.stream().filter(p -> p.getId().equals(l1ProfileId)).findFirst().orElseThrow().getIsCurrent()).isFalse();
        assertThat(history.stream().filter(p -> p.getId().equals(l2ProfileId)).findFirst().orElseThrow().getIsCurrent()).isTrue();
    }

    @Test
    void evidenceLifecycleVerificationResetAndZeroLegacyUserSkillWrites() throws Exception {
        SecurityUser student = createPersistedUser("p3ev", UserRole.STUDENT);
        SecurityUser other = createPersistedUser("p3ev2", UserRole.STUDENT);
        SecurityUser admin = createPersistedUser("p3adm", UserRole.ADMIN);
        Skill skill = pickExistingSkill();

        long legacyBefore = legacyUserSkillRepo.count();

        // Reject invalid proficiency (> 5)
        mockMvc.perform(post("/api/v2/evidence")
                        .with(user(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\":\"" + skill.getId() + "\",\"proficiencyLevel\":6,"
                                + "\"evidenceSource\":\"PROJECT\",\"title\":\"Bad\"}"))
                .andExpect(status().isBadRequest());

        // Reject unsafe URL scheme (javascript:)
        mockMvc.perform(post("/api/v2/evidence")
                        .with(user(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\":\"" + skill.getId() + "\",\"proficiencyLevel\":3,"
                                + "\"evidenceSource\":\"PROJECT\",\"title\":\"XSS\",\"artifactUrl\":\"javascript:alert(1)\"}"))
                .andExpect(status().isBadRequest());

        // Create valid evidence with NULL proficiency (unassessed) -> always starts UNVERIFIED
        MvcResult createRes = mockMvc.perform(post("/api/v2/evidence")
                        .with(user(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\":\"" + skill.getId() + "\",\"proficiencyLevel\":null,"
                                + "\"evidenceSource\":\"COURSEWORK\",\"title\":\"Algorithms Lab\","
                                + "\"artifactUrl\":\"https://example.edu/lab1\",\"issuer\":\"Uni\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("UNVERIFIED"))
                .andReturn();

        JsonNode created = objectMapper.readTree(createRes.getResponse().getContentAsString());
        assertThat(created.get("proficiencyLevel").isNull()).isTrue();
        String evId = created.get("id").asText();

        // Create a second evidence item for same skill with proficiency 0 (distinct from NULL!)
        mockMvc.perform(post("/api/v2/evidence")
                        .with(user(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\":\"" + skill.getId() + "\",\"proficiencyLevel\":0,"
                                + "\"evidenceSource\":\"SELF_REPORT\",\"title\":\"Baseline Check\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.proficiencyLevel").value(0));

        // Ownership isolation: another student cannot read/edit/delete
        mockMvc.perform(get("/api/v2/evidence/" + evId).with(user(other)))
                .andExpect(status().isNotFound());

        // Student cannot access admin endpoints -> 403
        mockMvc.perform(get("/api/admin/evidence").with(user(student)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/evidence/" + evId + "/verify")
                        .with(user(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verificationStatus\":\"VERIFIED\",\"rationale\":\"Trying self verify\"}"))
                .andExpect(status().isForbidden());

        // Admin verifies evidence -> actorId derived from authenticated admin principal
        mockMvc.perform(post("/api/admin/evidence/" + evId + "/verify")
                        .with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verificationStatus\":\"VERIFIED\",\"rationale\":\"Lab submission confirmed.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.verifiedBy").value(admin.getId()));

        // Student substantive edit resets verificationStatus to UNVERIFIED
        mockMvc.perform(put("/api/v2/evidence/" + evId)
                        .with(user(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillId\":\"" + skill.getId() + "\",\"proficiencyLevel\":4,"
                                + "\"evidenceSource\":\"COURSEWORK\",\"title\":\"Algorithms Lab v2\","
                                + "\"artifactUrl\":\"https://example.edu/lab2\",\"issuer\":\"Uni\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("UNVERIFIED"))
                .andExpect(jsonPath("$.proficiencyLevel").value(4));

        // Read-only Phase 4 handoff snapshot (evId was updated from null -> 4; second record remains 0)
        var snapshot = queryService.getEvidenceSnapshot(student.getId());
        assertThat(snapshot.activeSkillEvidence()).hasSize(2);
        assertThat(snapshot.activeSkillEvidence().stream().anyMatch(e -> Integer.valueOf(4).equals(e.proficiencyLevel()))).isTrue();
        assertThat(snapshot.activeSkillEvidence().stream().anyMatch(e -> Integer.valueOf(0).equals(e.proficiencyLevel()))).isTrue();

        // Admin audit trail contains CREATED, VERIFICATION_CHANGED, UPDATED (desc order)
        assertThat(auditRepo.findByEvidenceIdOrderByCreatedAtDesc(evId))
                .extracting(a -> a.getActionType())
                .containsExactlyInAnyOrder(
                        AssessmentEnums.EvidenceAuditAction.CREATED,
                        AssessmentEnums.EvidenceAuditAction.VERIFICATION_CHANGED,
                        AssessmentEnums.EvidenceAuditAction.UPDATED);

        // Soft-archive removes from active list/snapshot
        mockMvc.perform(delete("/api/v2/evidence/" + evId).with(user(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isArchived").value(true));
        assertThat(queryService.getEvidenceSnapshot(student.getId()).activeSkillEvidence()).hasSize(1);

        // ZERO writes to legacy user_skills
        assertThat(legacyUserSkillRepo.count()).isEqualTo(legacyBefore);
    }

    private String findOptionIdByValue(JsonNode item, int value) {
        for (JsonNode opt : item.get("options")) {
            if (opt.get("numericValue").asInt() == value) {
                return opt.get("optionId").asText();
            }
        }
        throw new IllegalStateException("No option with numericValue=" + value + " for " + item.get("itemCode"));
    }
}
