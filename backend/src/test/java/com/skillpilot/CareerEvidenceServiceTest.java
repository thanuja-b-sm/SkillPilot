package com.skillpilot;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.controller.CareerEvidenceController;
import com.skillpilot.dto.response.*;
import com.skillpilot.entity.*;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.exception.UnauthorizedException;
import com.skillpilot.repository.*;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.CareerEvidenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class CareerEvidenceServiceTest {

    private UserRepository userRepository;
    private UserTargetCareerRepository userTargetCareerRepository;
    private UserCareerInterestRepository userCareerInterestRepository;
    private UserInterestDomainRepository userInterestDomainRepository;
    private UserSkillRepository userSkillRepository;
    private SkillRepository skillRepository;
    private UserQuestionAnswerRepository userQuestionAnswerRepository;
    private ObjectMapper objectMapper;

    private CareerEvidenceService careerEvidenceService;
    private CareerEvidenceController careerEvidenceController;

    private User testUser;
    private Career career1;
    private Career career2;
    private Skill skillJava;
    private Skill skillSql;
    private Skill skillDocker;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        userTargetCareerRepository = mock(UserTargetCareerRepository.class);
        userCareerInterestRepository = mock(UserCareerInterestRepository.class);
        userInterestDomainRepository = mock(UserInterestDomainRepository.class);
        userSkillRepository = mock(UserSkillRepository.class);
        skillRepository = mock(SkillRepository.class);
        userQuestionAnswerRepository = mock(UserQuestionAnswerRepository.class);
        objectMapper = new ObjectMapper();

        careerEvidenceService = new CareerEvidenceService(
                userRepository,
                userTargetCareerRepository,
                userCareerInterestRepository,
                userInterestDomainRepository,
                userSkillRepository,
                skillRepository,
                userQuestionAnswerRepository,
                objectMapper
        );

        careerEvidenceController = new CareerEvidenceController(careerEvidenceService);

        testUser = User.builder()
                .id("u-123")
                .name("Jane Doe")
                .email("jane@example.com")
                .degreeLevel("Bachelor's Degree")
                .majorFieldOfStudy("Computer Science")
                .institutionName("Stanford University")
                .graduationYear(2024)
                .educationStatus("Completed")
                .educationSource(EvidenceSource.USER_PROVIDED)
                .educationConfidence(EvidenceConfidence.MEDIUM)
                .currentJobTitle("Junior Software Engineer")
                .currentIndustry("Cloud Computing")
                .experienceYears(2)
                .relevantExperienceYears(2)
                .employmentStatus("Full-Time")
                .experienceSource(EvidenceSource.USER_PROVIDED)
                .experienceConfidence(EvidenceConfidence.MEDIUM)
                .preferredWorkMode("Hybrid")
                .preferredEmploymentType("Full-Time")
                .weeklyHoursAvailable(15)
                .preferredLearningPace("Consistent")
                .preferredRoadmapDuration(6)
                .careerGoal("Become a Staff Cloud Architect")
                .workPreferencesSource(EvidenceSource.USER_PROVIDED)
                .workPreferencesConfidence(EvidenceConfidence.HIGH)
                .build();

        career1 = Career.builder().id("cloud-architect").title("Cloud Architect").category("Cloud & DevOps").build();
        career2 = Career.builder().id("data-engineer").title("Data Engineer").category("Data & AI").build();

        SkillCategory catBackend = SkillCategory.builder().id("cat-backend").name("Backend Development").build();
        skillJava = Skill.builder().id("skill-java").name("Java").skillCategory(catBackend).isActive(true).build();
        skillSql = Skill.builder().id("skill-sql").name("SQL").skillCategory(catBackend).isActive(true).build();
        skillDocker = Skill.builder().id("skill-docker").name("Docker").skillCategory(catBackend).isActive(true).build();
    }

    @Test
    @DisplayName("1. Career intent states are canonical (NOT_FOR_ME, INTERESTED, MAYBE)")
    void testCanonicalCareerIntentStates() {
        when(userRepository.findById("u-123")).thenReturn(Optional.of(testUser));
        when(skillRepository.findByIsActiveTrueOrderByNameAsc()).thenReturn(Collections.emptyList());

        LocalDateTime now = LocalDateTime.now();
        List<UserCareerInterest> interests = List.of(
                UserCareerInterest.builder()
                        .id("uci-1")
                        .user(testUser)
                        .career(career1)
                        .preference(CareerPreference.INTERESTED)
                        .source(EvidenceSource.USER_PROVIDED)
                        .confidence(EvidenceConfidence.HIGH)
                        .updatedAt(now)
                        .build(),
                UserCareerInterest.builder()
                        .id("uci-2")
                        .user(testUser)
                        .career(career2)
                        .preference(CareerPreference.NOT_FOR_ME)
                        .source(EvidenceSource.USER_PROVIDED)
                        .confidence(EvidenceConfidence.HIGH)
                        .updatedAt(now)
                        .build()
        );
        when(userCareerInterestRepository.findByUserId("u-123")).thenReturn(interests);

        CareerEvidenceSummaryResponse response = careerEvidenceService.getEvidenceSummary("u-123");

        assertThat(response.getCareerIntent()).hasSize(2);
        CareerIntentEvidenceDto notForMeDto = response.getCareerIntent().stream()
                .filter(i -> "data-engineer".equals(i.getCareerId()))
                .findFirst().orElseThrow();
        assertThat(notForMeDto.getPreference()).isEqualTo("NOT_FOR_ME");
        assertThat(notForMeDto.getSource()).isEqualTo("USER_PROVIDED");
        assertThat(notForMeDto.getConfidence()).isEqualTo("HIGH");
    }

    @Test
    @DisplayName("2. NOT_FOR_ME is not confused with missing preference (null)")
    void testNotForMeIsNotConfusedWithMissingPreference() {
        assertThat(CareerPreference.NOT_FOR_ME.isExcluded()).isTrue();
        assertThat(CareerPreference.DISMISSED.isExcluded()).isTrue();
        assertThat(CareerPreference.INTERESTED.isExcluded()).isFalse();
        assertThat(CareerPreference.MAYBE.isExcluded()).isFalse();

        // Null preference check
        CareerPreference nullPref = null;
        assertThat(nullPref != null && nullPref.isExcluded()).isFalse();
    }

    @Test
    @DisplayName("3. Target career remains distinct from preference")
    void testTargetCareerDistinctFromPreference() {
        when(userRepository.findById("u-123")).thenReturn(Optional.of(testUser));
        when(skillRepository.findByIsActiveTrueOrderByNameAsc()).thenReturn(Collections.emptyList());

        UserTargetCareer targetCareer = UserTargetCareer.builder()
                .id("utc-1")
                .user(testUser)
                .career(career1)
                .selectedAt(LocalDateTime.now())
                .build();
        when(userTargetCareerRepository.findByUserId("u-123")).thenReturn(Optional.of(targetCareer));

        List<UserCareerInterest> interests = List.of(
                UserCareerInterest.builder()
                        .id("uci-1")
                        .user(testUser)
                        .career(career2)
                        .preference(CareerPreference.INTERESTED)
                        .build()
        );
        when(userCareerInterestRepository.findByUserId("u-123")).thenReturn(interests);

        CareerEvidenceSummaryResponse response = careerEvidenceService.getEvidenceSummary("u-123");

        assertThat(response.getTargetCareer()).isNotNull();
        assertThat(response.getTargetCareer().getCareerId()).isEqualTo("cloud-architect");
        assertThat(response.getTargetCareer().getSource()).isEqualTo("USER_PROVIDED");

        assertThat(response.getCareerIntent()).hasSize(1);
        assertThat(response.getCareerIntent().get(0).getCareerId()).isEqualTo("data-engineer");
        assertThat(response.getCareerIntent().get(0).getPreference()).isEqualTo("INTERESTED");
    }

    @Test
    @DisplayName("4. Unassessed skill remains NULL / unknown and 5. Explicit level 0 remains 0")
    void testSkillNullVsExplicitZero() {
        when(userRepository.findById("u-123")).thenReturn(Optional.of(testUser));
        when(skillRepository.findByIsActiveTrueOrderByNameAsc())
                .thenReturn(List.of(skillJava, skillSql, skillDocker));

        LocalDateTime now = LocalDateTime.now();
        List<UserSkill> userSkills = List.of(
                // skillJava assessed at level 3
                UserSkill.builder()
                        .id("us-1")
                        .user(testUser)
                        .skill(skillJava)
                        .level(3)
                        .source(EvidenceSource.SELF_ASSESSMENT)
                        .confidence(EvidenceConfidence.MEDIUM)
                        .updatedAt(now)
                        .build(),
                // skillSql explicitly assessed at 0 (novice / no proficiency)
                UserSkill.builder()
                        .id("us-2")
                        .user(testUser)
                        .skill(skillSql)
                        .level(0)
                        .source(EvidenceSource.SELF_ASSESSMENT)
                        .confidence(EvidenceConfidence.MEDIUM)
                        .updatedAt(now)
                        .build()
                // skillDocker has NO record in UserSkill (unassessed)
        );
        when(userSkillRepository.findByUserId("u-123")).thenReturn(userSkills);

        CareerEvidenceSummaryResponse response = careerEvidenceService.getEvidenceSummary("u-123");

        assertThat(response.getSkills()).hasSize(3);

        SkillEvidenceDto javaDto = response.getSkills().stream()
                .filter(s -> "skill-java".equals(s.getSkillId()))
                .findFirst().orElseThrow();
        assertThat(javaDto.getCurrentLevel()).isEqualTo(3);
        assertThat(javaDto.getStatus()).isEqualTo("ASSESSED");
        assertThat(javaDto.getSource()).isEqualTo("SELF_ASSESSMENT");
        assertThat(javaDto.getConfidence()).isEqualTo("MEDIUM");

        SkillEvidenceDto sqlDto = response.getSkills().stream()
                .filter(s -> "skill-sql".equals(s.getSkillId()))
                .findFirst().orElseThrow();
        assertThat(sqlDto.getCurrentLevel()).isEqualTo(0);
        assertThat(sqlDto.getStatus()).isEqualTo("ASSESSED");
        assertThat(sqlDto.getSource()).isEqualTo("SELF_ASSESSMENT");

        SkillEvidenceDto dockerDto = response.getSkills().stream()
                .filter(s -> "skill-docker".equals(s.getSkillId()))
                .findFirst().orElseThrow();
        assertThat(dockerDto.getCurrentLevel()).isNull();
        assertThat(dockerDto.getStatus()).isEqualTo("UNASSESSED");
        assertThat(dockerDto.getSource()).isNull();
        assertThat(dockerDto.getConfidence()).isNull();
    }

    @Test
    @DisplayName("6. Education persists correctly with provenance metadata")
    void testEducationEvidence() {
        when(userRepository.findById("u-123")).thenReturn(Optional.of(testUser));
        when(skillRepository.findByIsActiveTrueOrderByNameAsc()).thenReturn(Collections.emptyList());

        CareerEvidenceSummaryResponse response = careerEvidenceService.getEvidenceSummary("u-123");

        EducationEvidenceDto edu = response.getEducation();
        assertThat(edu).isNotNull();
        assertThat(edu.isRecorded()).isTrue();
        assertThat(edu.getDegreeLevel()).isEqualTo("Bachelor's Degree");
        assertThat(edu.getMajorFieldOfStudy()).isEqualTo("Computer Science");
        assertThat(edu.getInstitutionName()).isEqualTo("Stanford University");
        assertThat(edu.getGraduationYear()).isEqualTo(2024);
        assertThat(edu.getSource()).isEqualTo("USER_PROVIDED");
        assertThat(edu.getConfidence()).isEqualTo("MEDIUM");
    }

    @Test
    @DisplayName("7. Experience persists correctly with provenance metadata")
    void testExperienceEvidence() {
        when(userRepository.findById("u-123")).thenReturn(Optional.of(testUser));
        when(skillRepository.findByIsActiveTrueOrderByNameAsc()).thenReturn(Collections.emptyList());

        CareerEvidenceSummaryResponse response = careerEvidenceService.getEvidenceSummary("u-123");

        ExperienceEvidenceDto exp = response.getExperience();
        assertThat(exp).isNotNull();
        assertThat(exp.isRecorded()).isTrue();
        assertThat(exp.getCurrentJobTitle()).isEqualTo("Junior Software Engineer");
        assertThat(exp.getCurrentIndustry()).isEqualTo("Cloud Computing");
        assertThat(exp.getExperienceYears()).isEqualTo(2);
        assertThat(exp.getSource()).isEqualTo("USER_PROVIDED");
        assertThat(exp.getConfidence()).isEqualTo("MEDIUM");
    }

    @Test
    @DisplayName("8. Assessment evidence is retrievable separately from skill proficiency")
    void testCareerAssessmentSeparatedFromSkills() {
        when(userRepository.findById("u-123")).thenReturn(Optional.of(testUser));
        when(skillRepository.findByIsActiveTrueOrderByNameAsc()).thenReturn(Collections.emptyList());

        Question q1 = Question.builder().id("q-1").question("Problem approach?").build();
        Question q2 = Question.builder().id("q-2").question("Technical output?").build();

        List<UserQuestionAnswer> answers = List.of(
                UserQuestionAnswer.builder()
                        .id("uqa-1")
                        .user(testUser)
                        .question(q1)
                        .selectedOptionIds("[\"opt-1-1\"]") // ANALYTICAL
                        .source(EvidenceSource.QUESTIONNAIRE)
                        .confidence(EvidenceConfidence.HIGH)
                        .build(),
                UserQuestionAnswer.builder()
                        .id("uqa-2")
                        .user(testUser)
                        .question(q2)
                        .selectedOptionIds("[\"opt-2-1\"]") // SYSTEMS
                        .source(EvidenceSource.QUESTIONNAIRE)
                        .confidence(EvidenceConfidence.HIGH)
                        .build()
        );
        when(userQuestionAnswerRepository.findByUserId("u-123")).thenReturn(answers);

        CareerEvidenceSummaryResponse response = careerEvidenceService.getEvidenceSummary("u-123");

        List<WorkOrientationSignalDto> orientations = response.getWorkOrientation();
        assertThat(orientations).hasSize(7);

        WorkOrientationSignalDto analytical = orientations.stream()
                .filter(o -> "ANALYTICAL".equals(o.getDimension()))
                .findFirst().orElseThrow();
        assertThat(analytical.isHasEvidence()).isTrue();
        assertThat(analytical.getScore()).isGreaterThan(0.0);
        assertThat(analytical.getSource()).isEqualTo("QUESTIONNAIRE");
        assertThat(analytical.getConfidence()).isEqualTo("HIGH");

        WorkOrientationSignalDto systems = orientations.stream()
                .filter(o -> "SYSTEMS".equals(o.getDimension()))
                .findFirst().orElseThrow();
        assertThat(systems.isHasEvidence()).isTrue();
        assertThat(systems.getScore()).isGreaterThan(0.0);
    }

    @Test
    @DisplayName("Pre-Flight Regression: answeredQuestionsCount <= totalRelevantQuestionsCount across all orientation dimensions")
    void testOrientationAnsweredCountNeverExceedsTotalRelevant() {
        when(userRepository.findById("u-123")).thenReturn(Optional.of(testUser));
        when(skillRepository.findByIsActiveTrueOrderByNameAsc()).thenReturn(Collections.emptyList());

        List<UserQuestionAnswer> allAnswers = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            Question q = Question.builder().id("q-" + i).question("Question " + i).build();
            allAnswers.add(UserQuestionAnswer.builder()
                    .id("uqa-" + i)
                    .user(testUser)
                    .question(q)
                    .selectedOptionIds("[\"opt-" + i + "-1\"]")
                    .source(EvidenceSource.QUESTIONNAIRE)
                    .confidence(EvidenceConfidence.HIGH)
                    .build());
        }
        when(userQuestionAnswerRepository.findByUserId("u-123")).thenReturn(allAnswers);

        CareerEvidenceSummaryResponse response = careerEvidenceService.getEvidenceSummary("u-123");
        List<WorkOrientationSignalDto> orientations = response.getWorkOrientation();

        assertThat(orientations).hasSize(7);
        for (WorkOrientationSignalDto signal : orientations) {
            assertThat(signal.getAnsweredQuestionsCount())
                    .as("Dimension %s: answered count must not exceed total relevant questions", signal.getDimension())
                    .isLessThanOrEqualTo(signal.getTotalRelevantQuestionsCount());
            assertThat(signal.getTotalRelevantQuestionsCount())
                    .as("Dimension %s: total relevant questions must be positive", signal.getDimension())
                    .isGreaterThan(0);
        }
    }

    @Test
    @DisplayName("9. Evidence source and 10. Timestamps are preserved")
    void testProvenanceAndTimestamps() {
        LocalDateTime timestamp = LocalDateTime.of(2026, 10, 6, 12, 0, 0);
        testUser.setUpdatedAt(timestamp);
        testUser.setEducationVerifiedAt(timestamp);

        when(userRepository.findById("u-123")).thenReturn(Optional.of(testUser));
        when(skillRepository.findByIsActiveTrueOrderByNameAsc()).thenReturn(Collections.emptyList());

        CareerEvidenceSummaryResponse response = careerEvidenceService.getEvidenceSummary("u-123");

        assertThat(response.getEducation().getSource()).isEqualTo("USER_PROVIDED");
        assertThat(response.getEducation().getConfidence()).isEqualTo("MEDIUM");
        assertThat(response.getEducation().getVerifiedAt()).isEqualTo(timestamp);
        assertThat(response.getWorkPreferences().getSource()).isEqualTo("USER_PROVIDED");
        assertThat(response.getWorkPreferences().getConfidence()).isEqualTo("HIGH");
    }

    @Test
    @DisplayName("11. Evidence coverage does not fabricate missing data")
    void testEvidenceCoverageCalculation() {
        // User with minimal data: no target career, no interests, no skills, no answers
        User minimalUser = User.builder()
                .id("u-minimal")
                .name("New User")
                .email("new@example.com")
                .build();

        when(userRepository.findById("u-minimal")).thenReturn(Optional.of(minimalUser));
        when(skillRepository.findByIsActiveTrueOrderByNameAsc()).thenReturn(Collections.emptyList());
        when(userTargetCareerRepository.findByUserId("u-minimal")).thenReturn(Optional.empty());
        when(userCareerInterestRepository.findByUserId("u-minimal")).thenReturn(Collections.emptyList());
        when(userInterestDomainRepository.findByUserId("u-minimal")).thenReturn(Collections.emptyList());
        when(userSkillRepository.findByUserId("u-minimal")).thenReturn(Collections.emptyList());
        when(userQuestionAnswerRepository.findByUserId("u-minimal")).thenReturn(Collections.emptyList());

        CareerEvidenceSummaryResponse response = careerEvidenceService.getEvidenceSummary("u-minimal");

        EvidenceCoverageDto coverage = response.getCoverage();
        assertThat(coverage).isNotNull();
        assertThat(coverage.getTotalDimensionsAssessed()).isEqualTo(0);
        assertThat(coverage.isBaselineEstablished()).isFalse();
        assertThat(coverage.getDimensionCoverage().get("CAREER_INTENT")).isEqualTo("NONE");
        assertThat(coverage.getDimensionCoverage().get("INTERESTS")).isEqualTo("NONE");
        assertThat(coverage.getDimensionCoverage().get("SKILLS")).isEqualTo("NONE");
        assertThat(coverage.getDimensionCoverage().get("EDUCATION")).isEqualTo("NONE");
        assertThat(coverage.getDimensionCoverage().get("EXPERIENCE")).isEqualTo("NONE");
        assertThat(coverage.getDimensionCoverage().get("WORK_ORIENTATION")).isEqualTo("NONE");
        assertThat(coverage.getDimensionCoverage().get("WORK_PREFERENCES")).isEqualTo("NONE");
    }

    @Test
    @DisplayName("16. Missing user throws ResourceNotFoundException")
    void testMissingUserThrowsNotFound() {
        when(userRepository.findById("u-unknown")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> careerEvidenceService.getEvidenceSummary("u-unknown"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found with id: 'u-unknown'");
    }

    @Test
    @DisplayName("17. CareerEvidenceController requires authentication")
    void testControllerRequiresAuthentication() {
        assertThatThrownBy(() -> careerEvidenceController.getCareerEvidence(null))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Full authentication is required");

        SecurityUser secUser = new SecurityUser(testUser);
        when(userRepository.findById("u-123")).thenReturn(Optional.of(testUser));
        when(skillRepository.findByIsActiveTrueOrderByNameAsc()).thenReturn(Collections.emptyList());

        ResponseEntity<CareerEvidenceSummaryResponse> response = careerEvidenceController.getCareerEvidence(secUser);
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getUserId()).isEqualTo("u-123");
    }
}
