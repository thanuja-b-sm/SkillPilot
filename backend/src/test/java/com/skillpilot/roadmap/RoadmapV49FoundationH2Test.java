package com.skillpilot.roadmap;

import com.skillpilot.dto.guidance.Phase4Dtos;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.Roadmap;
import com.skillpilot.entity.RoadmapTask;
import com.skillpilot.entity.SkillLearningProfile;
import com.skillpilot.entity.guidance.Phase4GuidanceEvaluation;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RoadmapV49FoundationH2Test {

    @Test
    void migratesV48ToV49PreservingDataAndEnforcingLineageConstraints() throws Exception {
        String dbName = "roadmap_v49_" + UUID.randomUUID().toString().replace("-", "");
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:" + dbName + ";DB_CLOSE_DELAY=-1;MODE=MySQL;CASE_INSENSITIVE_IDENTIFIERS=TRUE",
                "sa",
                ""
        );

        // 1. Migrate to V48 baseline
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").target("48").load().migrate();

        int profilesBeforeV49;
        int prereqsBeforeV49;
        int resourcesBeforeV49;
        String legacyCareerId = "software-engineer";
        String userId = "user-v48-test-00000000000000000001";
        String legacyRoadmapId = "rm-v48-legacy-00000000000000000001";
        String phaseId = "ph-v48-00000000000000000000000001";
        String milestoneId = "ms-v48-00000000000000000000000001";
        String legacyTaskId = "tk-v48-00000000000000000000000001";

        try (Connection c = ds.getConnection(); Statement s = c.createStatement()) {
            profilesBeforeV49 = queryInt(s, "SELECT COUNT(*) FROM skill_learning_profiles");
            prereqsBeforeV49 = queryInt(s, "SELECT COUNT(*) FROM skill_prerequisites");
            resourcesBeforeV49 = queryInt(s, "SELECT COUNT(*) FROM learning_resources");

            // Insert a legacy V5 roadmap + task BEFORE V49
            s.executeUpdate("INSERT INTO users (id, name, email, password_hash) VALUES ('" + userId + "', 'Legacy Student', 'legacy@test.local', 'hash')");
            s.executeUpdate("INSERT INTO roadmaps (id, user_id, target_career_id, duration_months, duration_weeks, weekly_hours, planned_hours, start_date, expected_end_date) "
                    + "VALUES ('" + legacyRoadmapId + "', '" + userId + "', '" + legacyCareerId + "', 6, 24, 8, 120.0, CURRENT_DATE, DATEADD('WEEK', 24, CURRENT_DATE))");
            s.executeUpdate("INSERT INTO roadmap_phases (id, roadmap_id, phase_order, title, objective, start_week, end_week) "
                    + "VALUES ('" + phaseId + "', '" + legacyRoadmapId + "', 1, 'Foundations', 'Build core skills', 1, 4)");
            s.executeUpdate("INSERT INTO roadmap_milestones (id, phase_id, skill_id, title, description, target_level, estimated_hours, start_week, end_week) "
                    + "VALUES ('" + milestoneId + "', '" + phaseId + "', 'python', 'Python', 'Learn Python', 3, 12.0, 1, 4)");
            s.executeUpdate("INSERT INTO roadmap_tasks (id, milestone_id, task_order, task_type, title, description, estimated_hours, planned_week) "
                    + "VALUES ('" + legacyTaskId + "', '" + milestoneId + "', 1, 'LEARN', 'Basics', 'Study basics', 2.0, 1)");
        }

        // 2. Apply V49
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").target("49").load().migrate();

        try (Connection c = ds.getConnection(); Statement s = c.createStatement()) {
            // 2a. Existing reference counts unchanged (no fabricated learning profiles)
            assertEquals(profilesBeforeV49, queryInt(s, "SELECT COUNT(*) FROM skill_learning_profiles"));
            assertEquals(prereqsBeforeV49, queryInt(s, "SELECT COUNT(*) FROM skill_prerequisites"));
            assertEquals(resourcesBeforeV49, queryInt(s, "SELECT COUNT(*) FROM learning_resources"));

            // 2b. Existing skill_learning_profiles receive default provenance and confidence
            assertEquals(profilesBeforeV49, queryInt(s,
                    "SELECT COUNT(*) FROM skill_learning_profiles WHERE provenance = 'CURATED_V17' AND confidence = 'MEDIUM'"));

            // 2c. Legacy V5 roadmap remains valid with NULL Phase 4 lineage and expected defaults
            try (ResultSet rs = s.executeQuery(
                    "SELECT source_evaluation_id, source_snapshot_sha256, source_config_version, "
                            + "capacity_buffer_ratio, version_number, supersedes_roadmap_id "
                            + "FROM roadmaps WHERE id = '" + legacyRoadmapId + "'")) {
                assertTrue(rs.next());
                assertNull(rs.getString("source_evaluation_id"));
                assertNull(rs.getString("source_snapshot_sha256"));
                assertNull(rs.getString("source_config_version"));
                assertEquals(0, new BigDecimal("0.85").compareTo(rs.getBigDecimal("capacity_buffer_ratio")));
                assertEquals(1, rs.getInt("version_number"));
                assertNull(rs.getString("supersedes_roadmap_id"));
            }

            // 2d. Legacy task remains valid with NULL traceability
            try (ResultSet rs = s.executeQuery(
                    "SELECT source_requirement_skill_id, learning_outcome, effort_provenance "
                            + "FROM roadmap_tasks WHERE id = '" + legacyTaskId + "'")) {
                assertTrue(rs.next());
                assertNull(rs.getString("source_requirement_skill_id"));
                assertNull(rs.getString("learning_outcome"));
                assertNull(rs.getString("effort_provenance"));
            }

            // 2e. Widened target_career_id VARCHAR(64) accepts career ID > 50 chars
            String longCareerId = "career-id-longer-than-fifty-characters-test-123456789012"; // 56 chars
            assertTrue(longCareerId.length() > 50 && longCareerId.length() <= 64);
            s.executeUpdate("INSERT INTO careers (id, title, category, description, is_active) "
                    + "VALUES ('" + longCareerId + "', 'Long ID Career', 'Technology', 'Desc', TRUE)");

            String evalId64 = "eval-" + "a".repeat(59); // exact 64 chars
            String sha64 = "b".repeat(64);
            s.executeUpdate("INSERT INTO phase4_guidance_evaluations "
                    + "(id, user_id, career_id, config_version, suitability_version, readiness_version, academic_alias_version, "
                    + "career_requirements_snapshot_sha256, input_snapshot_json, input_snapshot_sha256, "
                    + "suitability_coverage_pct, suitability_confidence, readiness_band, detail_json, is_current) "
                    + "VALUES ('" + evalId64 + "', '" + userId + "', '" + longCareerId + "', 'phase4-v1.0', 'suit-v1', 'read-v1', 'alias-v1', "
                    + "'" + sha64 + "', '{}', '" + sha64 + "', 0.00, 'LOW', 'EARLY_FOUNDATION', '{}', TRUE)");

            String v2RoadmapId = "rm-v49-new-00000000000000000000001";
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO roadmaps (id, user_id, target_career_id, duration_months, duration_weeks, weekly_hours, planned_hours, "
                            + "start_date, expected_end_date, source_evaluation_id, source_snapshot_sha256, source_config_version, "
                            + "capacity_buffer_ratio, version_number, supersedes_roadmap_id) "
                            + "VALUES (?, ?, ?, 6, 24, 8, 120.0, CURRENT_DATE, DATEADD('WEEK', 24, CURRENT_DATE), ?, ?, 'phase4-v1.0', 0.80, 2, ?)")) {
                ps.setString(1, v2RoadmapId);
                ps.setString(2, userId);
                ps.setString(3, longCareerId);
                ps.setString(4, evalId64);
                ps.setString(5, sha64);
                ps.setString(6, legacyRoadmapId);
                ps.executeUpdate();
            }

            // 2f. Deleting superseded roadmap nulls supersedes_roadmap_id (ON DELETE SET NULL)
            s.executeUpdate("DELETE FROM roadmaps WHERE id = '" + legacyRoadmapId + "'");
            try (ResultSet rs = s.executeQuery("SELECT supersedes_roadmap_id, source_evaluation_id, source_snapshot_sha256, capacity_buffer_ratio, version_number "
                    + "FROM roadmaps WHERE id = '" + v2RoadmapId + "'")) {
                assertTrue(rs.next());
                assertNull(rs.getString("supersedes_roadmap_id"));
                assertEquals(evalId64, rs.getString("source_evaluation_id"));
                assertEquals(sha64, rs.getString("source_snapshot_sha256"));
                assertEquals(0, new BigDecimal("0.80").compareTo(rs.getBigDecimal("capacity_buffer_ratio")));
                assertEquals(2, rs.getInt("version_number"));
            }

            // 2g. Deleting evaluation nulls source_evaluation_id (ON DELETE SET NULL)
            s.executeUpdate("DELETE FROM phase4_guidance_evaluations WHERE id = '" + evalId64 + "'");
            try (ResultSet rs = s.executeQuery("SELECT source_evaluation_id FROM roadmaps WHERE id = '" + v2RoadmapId + "'")) {
                assertTrue(rs.next());
                assertNull(rs.getString("source_evaluation_id"));
            }
        }
    }

    @Test
    void entityDefaultsAndTargetGapDtoExposeInputSnapshotSha256() {
        Roadmap roadmap = Roadmap.builder()
                .id("r1")
                .career(Career.builder().id("software-engineer").build())
                .build();
        assertEquals(0, new BigDecimal("0.85").compareTo(roadmap.getCapacityBufferRatio()));
        assertEquals(1, roadmap.getVersionNumber());
        assertNull(roadmap.getSourceEvaluation());
        assertNull(roadmap.getSourceSnapshotSha256());
        assertNull(roadmap.getSupersedesRoadmap());

        RoadmapTask task = RoadmapTask.builder().id("t1").build();
        assertNull(task.getSourceRequirementSkill());
        assertNull(task.getLearningOutcome());
        assertNull(task.getEffortProvenance());

        SkillLearningProfile profile = SkillLearningProfile.builder().id("p1").build();
        assertEquals("CURATED_V17", profile.getProvenance());
        assertEquals("MEDIUM", profile.getConfidence());

        String expectedHash = "c".repeat(64);
        Phase4Dtos.TargetGapAnalysisDto dto = new Phase4Dtos.TargetGapAnalysisDto(
                "software-engineer", "Software Engineer", "Technology",
                "PHASE4_GUIDANCE", "eval-123", null,
                true, false, null, "eval-123", null,
                "phase4-v1.0", "readiness-v1",
                null, null, null, null, null,
                0, 0, 0, 0,
                java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(),
                true, expectedHash
        );
        assertEquals(expectedHash, dto.inputSnapshotSha256());
    }

    private static int queryInt(Statement s, String sql) throws Exception {
        try (ResultSet rs = s.executeQuery(sql)) {
            assertTrue(rs.next());
            return rs.getInt(1);
        }
    }
}
