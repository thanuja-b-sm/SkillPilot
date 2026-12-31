package com.skillpilot.integration;

import com.skillpilot.dto.response.CareerRoadmapResponse;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.CareerSkillRequirement;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserRole;
import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.entity.assessment.PgAssessmentItem;
import com.skillpilot.entity.assessment.PgAssessmentOption;
import com.skillpilot.entity.assessment.StudentSkillEvidence;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.CareerSkillRequirementRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.repository.assessment.PgAssessmentOptionRepository;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.RoadmapService;
import com.skillpilot.service.TargetCareerService;
import com.skillpilot.service.assessment.ProgressiveAssessmentService;
import com.skillpilot.service.assessment.StudentEvidenceService;
import com.skillpilot.service.guidance.Phase4GuidanceEvaluationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Authoritative V52 MySQL 8 cross-journey integration test.
 *
 * Covers fresh Flyway V1->V52 schema verification, Phase 3 progressive assessment & evidence,
 * Phase 4 suitability/readiness evaluation, target career selection, Adaptive Roadmap v7.0
 * generation & persistence, and Admin Guidance/Assessment API authorization & responses.
 *
 * Strictly fails closed unless the active JDBC catalog is 'skillpilot_e2e' or 'skillpilot_test'.
 * Opt-in gate: -Dskillpilot.run.e2e.db.tests=true
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("e2e")
@EnabledIfSystemProperty(named = "skillpilot.run.e2e.db.tests", matches = "true")
class V52CrossJourneyMySqlIntegrationTest {

    private static final Set<String> ALLOWED_SCHEMAS = Set.of("skillpilot_e2e", "skillpilot_test");

    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;

    @Autowired private UserRepository userRepository;
    @Autowired private CareerRepository careerRepository;
    @Autowired private CareerSkillRequirementRepository requirementRepository;
    @Autowired private PgAssessmentOptionRepository optionRepository;

    @Autowired private ProgressiveAssessmentService assessmentService;
    @Autowired private StudentEvidenceService evidenceService;
    @Autowired private Phase4GuidanceEvaluationService evaluationService;
    @Autowired private TargetCareerService targetCareerService;
    @Autowired private RoadmapService roadmapService;

    private final List<String> createdUserIds = new ArrayList<>();

    @BeforeEach
    void verifyDisposableMySqlSchema() throws Exception {
        try (Connection conn = dataSource.getConnection()) {
            String catalog = conn.getCatalog();
            if (catalog == null || !ALLOWED_SCHEMAS.contains(catalog.toLowerCase(Locale.ROOT))) {
                throw new IllegalStateException(
                        "ABORTING: V52CrossJourneyMySqlIntegrationTest MUST run ONLY on "
                                + ALLOWED_SCHEMAS + ", got '" + catalog + "'.");
            }
        }
    }

    @AfterEach
    void cleanupTestUsers() {
        for (String uid : createdUserIds) {
            jdbc.update("DELETE FROM roadmap_activity WHERE roadmap_id IN (SELECT id FROM roadmaps WHERE user_id = ?)", uid);
            jdbc.update("DELETE FROM roadmap_tasks WHERE milestone_id IN (SELECT id FROM roadmap_milestones WHERE phase_id IN (SELECT id FROM roadmap_phases WHERE roadmap_id IN (SELECT id FROM roadmaps WHERE user_id = ?)))", uid);
            jdbc.update("DELETE FROM roadmap_milestones WHERE phase_id IN (SELECT id FROM roadmap_phases WHERE roadmap_id IN (SELECT id FROM roadmaps WHERE user_id = ?))", uid);
            jdbc.update("DELETE FROM roadmap_phases WHERE roadmap_id IN (SELECT id FROM roadmaps WHERE user_id = ?)", uid);
            jdbc.update("DELETE FROM roadmaps WHERE user_id = ?", uid);
            jdbc.update("DELETE FROM user_target_career_history WHERE user_id = ?", uid);
            jdbc.update("DELETE FROM user_target_careers WHERE user_id = ?", uid);
            jdbc.update("DELETE FROM phase4_guidance_evaluations WHERE user_id = ?", uid);
            jdbc.update("DELETE FROM student_skill_evidence_audit WHERE evidence_id IN (SELECT id FROM student_skill_evidence WHERE user_id = ?)", uid);
            jdbc.update("DELETE FROM student_skill_evidence WHERE user_id = ?", uid);
            jdbc.update("DELETE FROM student_interest_profiles WHERE user_id = ?", uid);
            jdbc.update("DELETE FROM pg_assessment_responses WHERE session_id IN (SELECT id FROM pg_assessment_sessions WHERE user_id = ?)", uid);
            jdbc.update("DELETE FROM pg_assessment_sessions WHERE user_id = ?", uid);
            jdbc.update("DELETE FROM users WHERE id = ?", uid);
        }
        createdUserIds.clear();
    }

    private SecurityUser createIsolatedUser(String prefix, UserRole role) {
        String id = prefix + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        User saved = userRepository.saveAndFlush(User.builder()
                .id(id)
                .email(id + "@e2e.skillpilot.test")
                .name("E2E " + prefix)
                .passwordHash("hashed-e2e-not-used")
                .role(role)
                .isActive(true)
                .isVerified(true)
                .majorFieldOfStudy("Computer Science")
                .degreeLevel("Bachelor's")
                .build());
        createdUserIds.add(id);
        return new SecurityUser(saved);
    }

    @Test
    void freshV52MigrationAndFullCrossJourneyFlowSucceeds() throws Exception {
        // 1. Verify MySQL 8 and Flyway V52
        String mysqlVersion = jdbc.queryForObject("SELECT VERSION()", String.class);
        assertThat(mysqlVersion).startsWith("8.");

        Integer flywayMaxVersion = jdbc.queryForObject(
                "SELECT MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE success = 1",
                Integer.class);
        assertThat(flywayMaxVersion).isEqualTo(52);

        Integer failedMigrations = jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = 0",
                Integer.class);
        assertThat(failedMigrations).isZero();

        // 2. Create isolated student & admin accounts
        SecurityUser student = createIsolatedUser("e2estu", UserRole.STUDENT);
        SecurityUser admin = createIsolatedUser("e2eadm", UserRole.ADMIN);

        // 3. Phase 3: consent -> Level 1 progressive assessment -> completed profile
        assessmentService.recordConsent(student.getId());
        var startResult = assessmentService.startOrResumeSession(
                student.getId(),
                AssessmentEnums.AssessmentLevel.LEVEL_1,
                null,
                "e2e-idem-" + student.getId()
        );
        String sessionId = startResult.session().getId();
        List<PgAssessmentItem> assignedItems = assessmentService.getAssignedItems(startResult.session());
        assertThat(assignedItems).isNotEmpty();

        for (PgAssessmentItem item : assignedItems) {
            List<PgAssessmentOption> opts = optionRepository.findByItemIdOrderByDisplayOrderAsc(item.getId());
            assertThat(opts).isNotEmpty();
            // Pick a valid middle option deterministically
            PgAssessmentOption chosen = opts.get(opts.size() / 2);
            assessmentService.saveResponse(student.getId(), sessionId, item.getId(), chosen.getId());
        }

        var completion = assessmentService.completeSession(student.getId(), sessionId);
        assertThat(completion.profile()).isNotNull();
        assertThat(completion.profile().getIsCurrent()).isTrue();
        assertThat(completion.session().getStatus()).isEqualTo(AssessmentEnums.SessionStatus.COMPLETED);

        // 4. Phase 3: dynamically pick an active career with skill requirements & record self-reported evidence
        Career targetCareer = careerRepository.findByIsActiveTrue().stream()
                .filter(c -> requirementRepository.findByCareerId(c.getId()).size() >= 2)
                .sorted(Comparator.comparing(Career::getId))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Expected at least one active career with >= 2 skill requirements."));

        List<CareerSkillRequirement> requirements = requirementRepository.findByCareerId(targetCareer.getId());
        CareerSkillRequirement firstReq = requirements.get(0);
        int declaredLevel = Math.max(0, (firstReq.getRequiredLevel() != null ? firstReq.getRequiredLevel() : 2) - 1);

        StudentSkillEvidence evidence = evidenceService.create(
                student.getId(),
                firstReq.getSkill().getId(),
                declaredLevel,
                AssessmentEnums.SkillEvidenceSource.SELF_REPORT,
                "E2E self-reported coursework",
                "Automated cross-journey validation evidence",
                null,
                "University Lab",
                LocalDate.of(2026, 12, 1)
        );
        assertThat(evidence.getVerificationStatus()).isEqualTo(AssessmentEnums.VerificationStatus.UNVERIFIED);

        // 5. Phase 4: evaluate all active careers and verify snapshot integrity
        List<Phase4GuidanceEvaluationService.EvaluationView> evaluations =
                evaluationService.evaluateAllActiveCareers(student.getId());
        assertThat(evaluations).isNotEmpty();

        Phase4GuidanceEvaluationService.EvaluationView targetEval = evaluations.stream()
                .filter(ev -> targetCareer.getId().equals(ev.entity().getCareer().getId()))
                .findFirst()
                .orElseThrow();
        assertThat(targetEval.snapshotChecksumValid()).isTrue();
        assertThat(targetEval.entity().getIsCurrent()).isTrue();
        assertThat(targetEval.detail().readiness().readinessScore()).isNotNull();

        // 6. Select target career referencing the authoritative Phase 4 evaluation
        var targetResponse = targetCareerService.setTargetCareer(
                student.getId(),
                targetCareer.getId(),
                "GUIDANCE_V2",
                targetEval.entity().getId()
        );
        assertThat(targetResponse.getCareerId()).isEqualTo(targetCareer.getId());

        // 7. Generate and persist Adaptive Roadmap Engine v7.0 plan
        CareerRoadmapResponse generated = roadmapService.generateAndPersistRoadmap(
                student.getId(),
                6,
                8,
                new BigDecimal("0.85"),
                "INTERMEDIATE",
                "hands-on projects"
        );
        assertThat(generated).isNotNull();
        assertThat(generated.getCareerId()).isEqualTo(targetCareer.getId());
        assertThat(generated.getVersionNumber()).isEqualTo(1);
        assertThat(generated.getSourceEvaluationId()).isEqualTo(targetEval.entity().getId());
        assertThat(generated.getCapacityBufferRatio()).isEqualTo(0.85);
        assertThat(generated.getPhases()).isNotEmpty();

        CareerRoadmapResponse reloaded = roadmapService.getRoadmapForUser(student.getId());
        assertThat(reloaded.getId()).isEqualTo(generated.getId());
        assertThat(reloaded.getCareerId()).isEqualTo(targetCareer.getId());

        // 8. Admin Guidance & Assessment API authorization & contract verification
        mockMvc.perform(get("/api/admin/guidance/summary"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/admin/guidance/summary").with(user(student)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/assessment/overview").with(user(student)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/guidance/summary").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeConfigVersion").isNotEmpty())
                .andExpect(jsonPath("$.roadmapCapacityBufferRatio").exists());

        mockMvc.perform(get("/api/admin/guidance/configs").with(user(admin)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/assessment/overview").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publishedVersionCode").isNotEmpty())
                .andExpect(jsonPath("$.activeItemCount").value(36))
                .andExpect(jsonPath("$.activeRuleCount").value(3));

        mockMvc.perform(get("/api/admin/assessment/versions").with(user(admin)))
                .andExpect(status().isOk());

        // Verify removed legacy admin endpoints are genuinely gone
        mockMvc.perform(get("/api/admin/config").with(user(admin)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/admin/matching-config").with(user(admin)))
                .andExpect(status().isNotFound());
    }
}
