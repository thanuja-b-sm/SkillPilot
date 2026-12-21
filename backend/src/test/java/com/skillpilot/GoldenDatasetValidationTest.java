package com.skillpilot;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.request.RelevantSkillsRequest;
import com.skillpilot.dto.response.CareerCategoryResponse;
import com.skillpilot.dto.response.CareerResponse;
import com.skillpilot.dto.response.RelevantSkillResponse;
import com.skillpilot.dto.response.SystemHealthResponse;
import com.skillpilot.entity.*;
import com.skillpilot.repository.*;
import com.skillpilot.service.CareerDiscoveryService;
import com.skillpilot.service.CareerService;
import com.skillpilot.service.SkillService;
import com.skillpilot.service.SystemConfigService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class GoldenDatasetValidationTest {

    @Autowired
    private CareerRepository careerRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private SkillCategoryRepository skillCategoryRepository;

    @Autowired
    private CareerSkillRequirementRepository requirementRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private QuestionSkillMappingRepository mappingRepository;

    @Autowired
    private CareerService careerService;

    @Autowired
    private SkillService skillService;

    @Autowired
    private SystemConfigService systemConfigService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private UserQuestionAnswerRepository answerRepository;

    @Autowired
    private CareerOrientationProfileRepository orientationProfileRepository;

    @Autowired
    private CareerEducationProfileRepository educationProfileRepository;

    @Autowired
    private CareerTransferableRoleRepository transferableRoleRepository;

    @Autowired
    private CareerDiscoveryService careerDiscoveryService;

    @Autowired
    private LearningResourceRepository learningResourceRepository;

    @Autowired
    private LearningResourceSkillRepository learningResourceSkillRepository;

    @Test
    @DisplayName("Verify exactly 10-12 active careers across curated universe")
    void testActiveCareersCountAndUniverse() {
        List<Career> activeCareers = careerRepository.findByIsActiveTrue();
        assertThat(activeCareers).hasSize(12);

        Set<String> titles = activeCareers.stream().map(Career::getTitle).collect(Collectors.toSet());
        assertThat(titles).containsExactlyInAnyOrder(
                "Software Engineer",
                "Backend Developer",
                "Frontend Developer",
                "Data Analyst",
                "Data Scientist",
                "Data Engineer",
                "Machine Learning Engineer",
                "Cloud / DevOps Engineer",
                "Cybersecurity Analyst",
                "UI/UX Designer",
                "Business Intelligence Analyst",
                "AI Solutions Engineer"
        );
    }

    @Test
    @DisplayName("Verify career categories taxonomy (exactly 6 categories)")
    void testCareerCategories() {
        List<CareerCategoryResponse> categories = careerService.getActiveCategories();
        assertThat(categories).hasSize(6);

        Set<String> categoryNames = categories.stream().map(CareerCategoryResponse::getName).collect(Collectors.toSet());
        assertThat(categoryNames).containsExactlyInAnyOrder(
                "Software Engineering",
                "Data & Analytics",
                "AI & Machine Learning",
                "Cloud & Infrastructure",
                "Cybersecurity",
                "Design & Creative"
        );
    }

    @Test
    @DisplayName("Verify 30-40 active skills across exactly 6 skill categories")
    void testActiveSkillsAndCategories() {
        List<Skill> activeSkills = skillRepository.findByIsActiveTrue();
        assertThat(activeSkills.size()).isBetween(30, 40);
        assertThat(activeSkills).hasSize(38);

        List<SkillCategory> skillCategories = skillCategoryRepository.findByIsActiveTrueOrderByDisplayOrderAsc();
        assertThat(skillCategories).hasSize(6);

        Set<String> categoryNames = skillCategories.stream().map(SkillCategory::getName).collect(Collectors.toSet());
        assertThat(categoryNames).containsExactlyInAnyOrder(
                "Programming & Development",
                "Data & Analytics",
                "Cloud & Platforms",
                "Cybersecurity",
                "Design & Creative",
                "Professional Skills"
        );

        for (Skill s : activeSkills) {
            assertThat(s.getSkillCategory()).isNotNull();
            assertThat(s.getCategoryName()).isNotBlank();
        }
    }

    @Test
    @DisplayName("Verify every career has 5-10 requirements and no orphan skills or careers")
    void testRequirementsAndNoOrphans() {
        List<Career> activeCareers = careerRepository.findByIsActiveTrue();
        List<Skill> activeSkills = skillRepository.findByIsActiveTrue();

        for (Career c : activeCareers) {
            List<CareerSkillRequirement> reqs = requirementRepository.findByCareerId(c.getId());
            assertThat(reqs.size())
                    .as("Career '%s' should have between 5 and 10 requirements", c.getTitle())
                    .isBetween(5, 10);

            boolean hasEssential = reqs.stream().anyMatch(r -> Boolean.TRUE.equals(r.getIsEssential()));
            assertTrue(hasEssential, "Career '" + c.getTitle() + "' must have at least one essential skill");
        }

        // Verify no orphan skills: every active skill is required by at least one career
        for (Skill s : activeSkills) {
            List<CareerSkillRequirement> reqs = requirementRepository.findBySkillId(s.getId());
            assertThat(reqs)
                    .as("Skill '%s' should be assigned to at least one career", s.getName())
                    .isNotEmpty();
        }

        // Verify system diagnostics health score is 100 with zero warnings and zero errors
        SystemHealthResponse health = systemConfigService.getSystemHealth();
        assertThat(health.getStatus()).isEqualTo("HEALTHY");
        assertThat(health.getHealthScore()).isEqualTo(100);
        assertThat(health.getWarnings()).isEmpty();
        assertThat(health.getErrors()).isEmpty();
    }

    @Test
    @DisplayName("Verify 10-15 active assessment questions with valid options and full skill coverage")
    void testAssessmentQuestions() {
        List<Question> questions = questionRepository.findByIsActiveTrueOrderByDisplayOrderAsc();
        assertThat(questions.size()).isBetween(10, 15);
        assertThat(questions).hasSize(12);

        for (Question q : questions) {
            assertThat(q.getOptions()).isNotEmpty();
            boolean hasMapping = q.getOptions().stream()
                    .anyMatch(opt -> opt.getAssociatedSkills() != null && !opt.getAssociatedSkills().isEmpty());
            assertTrue(hasMapping, "Question '" + q.getQuestion() + "' must have options with skill mappings");
        }

        // Every active skill must have question option mappings
        List<Skill> activeSkills = skillRepository.findByIsActiveTrue();
        for (Skill s : activeSkills) {
            List<QuestionSkillMapping> mappings = mappingRepository.findBySkillId(s.getId());
            assertThat(mappings)
                    .as("Skill '%s' must have questionnaire option mappings", s.getName())
                    .isNotEmpty();
        }
    }

    @Test
    @DisplayName("Scenario 1: Select 'Data & Analytics' -> Expected careers: Data Analyst, Data Scientist, Data Engineer, BI Analyst")
    void testScenario1DataAnalyticsDiscovery() {
        List<CareerResponse> careers = careerService.getActiveCareersByCategories(List.of("Data & Analytics"));
        Set<String> titles = careers.stream().map(CareerResponse::getTitle).collect(Collectors.toSet());

        assertThat(titles).contains(
                "Data Analyst",
                "Data Scientist",
                "Data Engineer",
                "Business Intelligence Analyst"
        );
    }

    @Test
    @DisplayName("Scenario 2: Select 'AI & Machine Learning' -> Expected: Data Scientist, ML Engineer, AI Solutions Engineer")
    void testScenario2AIMachineLearningDiscovery() {
        List<CareerResponse> careers = careerService.getActiveCareersByCategories(List.of("AI & Machine Learning"));
        Set<String> titles = careers.stream().map(CareerResponse::getTitle).collect(Collectors.toSet());

        assertThat(titles).contains(
                "Data Scientist",
                "Machine Learning Engineer",
                "AI Solutions Engineer"
        );
    }

    @Test
    @DisplayName("Scenario 3: Select 'Software Engineering' -> Expected: Software Engineer, Backend Developer, Frontend Developer")
    void testScenario3SoftwareEngineeringDiscovery() {
        List<CareerResponse> careers = careerService.getActiveCareersByCategories(List.of("Software Engineering"));
        Set<String> titles = careers.stream().map(CareerResponse::getTitle).collect(Collectors.toSet());

        assertThat(titles).containsExactlyInAnyOrder(
                "Software Engineer",
                "Backend Developer",
                "Frontend Developer"
        );
    }

    @Test
    @DisplayName("Scenario 4: Select multiple domains -> Verify deduplicated career directions")
    void testScenario4MultipleDomainsDeduplication() {
        List<CareerResponse> careers = careerService.getActiveCareersByCategories(List.of("Data & Analytics", "AI & Machine Learning"));
        List<String> ids = careers.stream().map(CareerResponse::getId).collect(Collectors.toList());

        // Ensure no duplicates
        Set<String> uniqueIds = new HashSet<>(ids);
        assertThat(ids).hasSameSizeAs(uniqueIds);

        Set<String> titles = careers.stream().map(CareerResponse::getTitle).collect(Collectors.toSet());
        assertThat(titles).contains(
                "Data Analyst",
                "Data Scientist",
                "Data Engineer",
                "Business Intelligence Analyst",
                "Machine Learning Engineer",
                "AI Solutions Engineer"
        );
    }

    @Test
    @DisplayName("Scenario 5: Career preferences (INTERESTED, MAYBE, NOT_FOR_ME) change relevant skill ranking correctly")
    void testScenario5CareerPreferencesAffectSkillRanking() {
        // Preference: software-engineer = INTERESTED (1.0), backend-developer = MAYBE (0.5), frontend-developer = NOT_FOR_ME (0.0)
        Map<String, String> prefs = Map.of(
                "software-engineer", "INTERESTED",
                "backend-developer", "MAYBE",
                "frontend-developer", "NOT_FOR_ME"
        );

        RelevantSkillsRequest request = RelevantSkillsRequest.builder()
                .careerPreferences(prefs)
                .build();

        List<RelevantSkillResponse> rankedSkills = skillService.getRelevantSkills(request, null);
        assertThat(rankedSkills).isNotEmpty();

        // Skills exclusive to frontend-developer (e.g. React, TypeScript) should be excluded since frontend is NOT_FOR_ME
        Set<String> skillIds = rankedSkills.stream().map(RelevantSkillResponse::getSkillId).collect(Collectors.toSet());
        assertThat(skillIds).doesNotContain("react");

        // Skill in INTERESTED career (e.g., data-structures-algorithms) should be present
        assertThat(skillIds).contains("data-structures-algorithms");
    }

    @Test
    @DisplayName("Scenario 6: Rate skills -> Verify user_skills are persisted")
    void testScenario6RateSkillsPersistence() {
        User testUser = userRepository.save(User.builder()
                .id(UUID.randomUUID().toString())
                .name("Test Dev User")
                .email("testdev." + UUID.randomUUID() + "@example.com")
                .passwordHash("hashed")
                .role(UserRole.STUDENT)
                .build());

        Skill pythonSkill = skillRepository.findById("python").orElseThrow();

        UserSkill userSkill = UserSkill.builder()
                .id(UUID.randomUUID().toString())
                .user(testUser)
                .skill(pythonSkill)
                .level(4)
                .build();

        userSkillRepository.saveAndFlush(userSkill);

        List<UserSkill> persisted = userSkillRepository.findByUserId(testUser.getId());
        assertThat(persisted).hasSize(1);
        assertThat(persisted.get(0).getSkill().getId()).isEqualTo("python");
        assertThat(persisted.get(0).getLevel()).isEqualTo(4);
    }

    @Test
    @DisplayName("Scenario 7: Complete assessment -> Verify answers are persisted")
    void testScenario7AssessmentAnswersPersistence() throws Exception {
        User testUser = userRepository.save(User.builder()
                .id(UUID.randomUUID().toString())
                .name("Assessment User")
                .email("assess." + UUID.randomUUID() + "@example.com")
                .passwordHash("hashed")
                .role(UserRole.STUDENT)
                .build());

        Question q1 = questionRepository.findById("q-1").orElseThrow();
        String jsonOptions = new ObjectMapper().writeValueAsString(List.of("opt-1-1"));

        UserQuestionAnswer answer = UserQuestionAnswer.builder()
                .id(UUID.randomUUID().toString())
                .user(testUser)
                .question(q1)
                .selectedOptionIds(jsonOptions)
                .build();

        answerRepository.saveAndFlush(answer);

        List<UserQuestionAnswer> answers = answerRepository.findByUserId(testUser.getId());
        assertThat(answers).hasSize(1);
        assertThat(answers.get(0).getQuestion().getId()).isEqualTo("q-1");
        assertThat(answers.get(0).getSelectedOptionIds()).contains("opt-1-1");
    }

    @Test
    @DisplayName("Verify v5 career orientation profiles exist for all 12 active careers")
    void testGoldenCareersOrientationProfiles() {
        List<Career> activeCareers = careerRepository.findByIsActiveTrue();
        assertThat(activeCareers).hasSize(12);

        for (Career career : activeCareers) {
            List<CareerOrientationProfile> profiles = orientationProfileRepository.findByCareerId(career.getId());
            assertThat(profiles)
                    .as("Career %s must have orientation profiles mapped", career.getTitle())
                    .isNotEmpty();

            for (CareerOrientationProfile p : profiles) {
                assertThat(p.getExpectedScore()).isBetween(0.0, 100.0);
                assertThat(p.getImportanceWeight()).isGreaterThan(0.0);
                assertThat(p.getDimension()).isNotBlank();
            }
        }
    }

    @Test
    @DisplayName("Verify v5 career education profiles exist for all 12 active careers")
    void testGoldenCareersEducationProfiles() {
        List<Career> activeCareers = careerRepository.findByIsActiveTrue();

        for (Career career : activeCareers) {
            List<CareerEducationProfile> eduProfiles = educationProfileRepository.findByCareerId(career.getId());
            assertThat(eduProfiles)
                    .as("Career %s must have education profiles mapped", career.getTitle())
                    .isNotEmpty();

            for (CareerEducationProfile ep : eduProfiles) {
                assertThat(ep.getFieldOfStudy()).isNotBlank();
                assertThat(ep.getRelevanceScore()).isBetween(0.5, 1.0);
                assertThat(ep.getRelevanceTier()).isIn("PRIMARY", "TRANSFERABLE", "ADJACENT");
            }
        }
    }

    @Test
    @DisplayName("Verify v5 career transferable roles exist for all 12 active careers")
    void testGoldenCareersTransferableRoles() {
        List<Career> activeCareers = careerRepository.findByIsActiveTrue();

        for (Career career : activeCareers) {
            List<CareerTransferableRole> roles = transferableRoleRepository.findByCareerId(career.getId());
            assertThat(roles)
                    .as("Career %s must have transferable roles mapped", career.getTitle())
                    .isNotEmpty();

            for (CareerTransferableRole tr : roles) {
                assertThat(tr.getRoleTitle()).isNotBlank();
                assertThat(tr.getRelevanceScore()).isBetween(0.5, 1.0);
                assertThat(tr.getTransferRationale()).isNotBlank();
            }
        }
    }

    @Test
    @DisplayName("Verify all 12 active careers are scoreable in v5 without division-by-zero or NaN")
    void testAllTwelveCareersAreDeterministicallyScoreableInV5() {
        User testUser = userRepository.save(User.builder()
                .id(UUID.randomUUID().toString())
                .name("Scoring Test User")
                .email("score." + UUID.randomUUID() + "@example.com")
                .passwordHash("hashed")
                .role(UserRole.STUDENT)
                .degreeLevel("Bachelor's Degree")
                .majorFieldOfStudy("Computer Science")
                .currentJobTitle("Software Engineer")
                .experienceYears(2)
                .build());

        var matches = careerDiscoveryService.calculateAndPersistCareerMatches(testUser.getId());
        assertThat(matches).hasSize(12);

        for (var match : matches) {
            assertThat(match.getFitScore()).isNotNull();
            assertThat(match.getFitScore()).isBetween(0, 100);
            assertThat(match.getAlgorithmVersion()).isEqualTo("Deterministic Algorithm v5.0");
            assertThat(match.getConfidence()).isIn("HIGH", "MEDIUM", "LOW", "INSUFFICIENT_EVIDENCE");
            assertThat(match.getRecommendationLevel()).isIn("STRONG_MATCH", "GOOD_MATCH", "POSSIBLE_MATCH", "LOW_MATCH", "INSUFFICIENT_EVIDENCE", "NOT_FOR_ME");
            assertThat(match.getDimensionScores()).isNotEmpty();
            for (Double score : match.getDimensionScores().values()) {
                assertThat(score).isNotNull();
                assertThat(score).isBetween(0.0, 100.0);
                assertThat(score.isNaN()).isFalse();
                assertThat(score.isInfinite()).isFalse();
            }
        }
    }

    @Autowired
    private com.skillpilot.service.SkillGapAnalysisEngine skillGapAnalysisEngine;

    @Autowired
    private SkillPrerequisiteRepository prerequisiteRepository;

    @Test
    @DisplayName("Verify all 12 active careers produce deterministic Skill Gap v4.5 diagnostics")
    void testAllTwelveCareersProduceAuthoritativeSkillGapV45Diagnostics() {
        List<Career> activeCareers = careerRepository.findByIsActiveTrue();
        assertThat(activeCareers).hasSize(12);

        for (Career career : activeCareers) {
            var response = skillGapAnalysisEngine.analyze(career, Collections.emptyList(), null);

            assertThat(response).isNotNull();
            assertThat(response.getAlgorithmVersion()).isEqualTo("Skill Gap v4.5");
            assertThat(response.getCareer()).isNotNull();
            assertThat(response.getReadinessScore()).isBetween(0, 100);
            assertThat(response.getEvidenceCoverage()).isBetween(0, 100);
            assertThat(response.getSummary()).isNotNull();
            assertThat(response.getSummary().getTotalRequirements()).isGreaterThan(0);
            assertThat(response.getRequirements()).isNotEmpty();
            assertThat(response.getCategoryDiagnostics()).isNotEmpty();

            for (var req : response.getRequirements()) {
                assertThat(req.getSkillId()).isNotBlank();
                assertThat(req.getSkillName()).isNotBlank();
                assertThat(req.getCategoryName()).isNotBlank();
                assertThat(req.getStatus()).isIn("AT_BENCHMARK", "DEVELOPING", "SIGNIFICANT_GAP", "UNASSESSED");
                assertThat(req.getPriority()).isIn("CRITICAL", "HIGH", "MEDIUM", "LOW");
                assertThat(req.getDependencyStatus()).isIn("BLOCKS_OTHER_REQUIREMENTS", "BLOCKED_BY_PREREQUISITES", "INDEPENDENT");
                assertThat(req.getReadinessImpact()).isNotBlank();
                assertThat(req.getNextAction()).isNotBlank();
                assertThat(req.getWhyItMatters()).isNotBlank();
            }

            for (var catDiag : response.getCategoryDiagnostics()) {
                assertThat(catDiag.getCategoryName()).isNotBlank();
                assertThat(catDiag.getTotalRequirements()).isGreaterThan(0);
                assertThat(catDiag.getCategoryReadiness()).isBetween(0, 100);
            }

            if (!response.getFocusFirst().isEmpty()) {
                for (var ff : response.getFocusFirst()) {
                    assertThat(ff.getSkillId()).isNotBlank();
                    assertThat(ff.getFocusReason()).isNotBlank();
                    assertThat(ff.getStatus()).isNotEqualTo("AT_BENCHMARK");
                }
            }
        }
    }

    @Test
    @DisplayName("Verify active skill prerequisites form an acyclic directed graph (no cycles)")
    void testSkillPrerequisitesDAGHasNoCycles() {
        List<SkillPrerequisite> activePrereqs = prerequisiteRepository.findByIsActiveTrueOrderByPriorityOrderAsc();
        assertThat(activePrereqs).isNotEmpty();

        // Build adjacency list: skill -> prerequisites
        Map<String, List<String>> adj = new HashMap<>();
        for (SkillPrerequisite sp : activePrereqs) {
            String skillId = sp.getSkill().getId();
            String prereqId = sp.getPrerequisiteSkill().getId();
            adj.computeIfAbsent(skillId, k -> new ArrayList<>()).add(prereqId);
        }

        // DFS cycle detection (coloring: 0 = unvisited, 1 = visiting, 2 = visited)
        Map<String, Integer> color = new HashMap<>();
        for (String node : adj.keySet()) {
            if (color.getOrDefault(node, 0) == 0) {
                boolean hasCycle = checkCycleDfs(node, adj, color);
                assertThat(hasCycle)
                        .as("Cycle detected in skill prerequisites starting from node: " + node)
                        .isFalse();
            }
        }
    }

    private boolean checkCycleDfs(String u, Map<String, List<String>> adj, Map<String, Integer> color) {
        color.put(u, 1); // visiting
        List<String> neighbors = adj.getOrDefault(u, Collections.emptyList());
        for (String v : neighbors) {
            int c = color.getOrDefault(v, 0);
            if (c == 1) {
                return true; // cycle detected
            }
            if (c == 0 && checkCycleDfs(v, adj, color)) {
                return true;
            }
        }
        color.put(u, 2); // visited
        return false;
    }

    @Test
    @DisplayName("Verify Golden Learning Resources Integrity & 38-Skill Coverage")
    void testGoldenLearningResourcesIntegrity() {
        List<LearningResource> resources = learningResourceRepository.findAll();
        assertThat(resources.size())
                .as("Should have at least 38 curated learning resources for the golden dataset")
                .isGreaterThanOrEqualTo(38);

        // Check for duplicate URLs
        Set<String> urls = new HashSet<>();
        for (LearningResource r : resources) {
            assertThat(r.getUrl()).isNotBlank();
            assertThat(r.getUrl()).matches("^https?://.+");
            assertThat(r.getTitle()).isNotBlank();
            assertThat(r.getProvider()).isNotBlank();
            assertThat(r.getResourceType()).isNotNull();
            assertThat(r.getStatus()).isEqualTo(LearningResourceStatus.ACTIVE);
            assertThat(urls.add(r.getUrl()))
                    .as("Duplicate URL found in learning resources: " + r.getUrl())
                    .isTrue();
        }

        // Verify mapped skills
        List<LearningResourceSkill> mappings = learningResourceSkillRepository.findAll();
        assertThat(mappings).isNotEmpty();

        Set<String> coveredSkillIds = new HashSet<>();
        for (LearningResourceSkill m : mappings) {
            assertThat(m.getSkill()).isNotNull();
            assertThat(m.getSkill().getId()).isNotBlank();
            // Verify skill exists in database
            assertThat(skillRepository.existsById(m.getSkill().getId()))
                    .as("Mapped skill must exist in skills table: " + m.getSkill().getId())
                    .isTrue();
            coveredSkillIds.add(m.getSkill().getId());
        }

        // All 38 active skills must have at least one mapped learning resource
        List<Skill> activeSkills = skillRepository.findByIsActiveTrueOrderByNameAsc();
        for (Skill s : activeSkills) {
            assertThat(coveredSkillIds.contains(s.getId()))
                    .as("Skill must have at least 1 learning resource mapped: " + s.getId() + " (" + s.getName() + ")")
                    .isTrue();
        }
    }
}
