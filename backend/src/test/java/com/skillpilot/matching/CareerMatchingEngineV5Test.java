package com.skillpilot.matching;

import com.skillpilot.entity.*;
import com.skillpilot.service.matching.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

class CareerMatchingEngineV5Test {

    private CareerMatchingEngineV5 engine;
    private Career cloudDevOpsCareer;
    private Career dataScientistCareer;

    @BeforeEach
    void setUp() {
        SkillFitCalculator skillCalc = new SkillFitCalculator();
        InterestAlignmentCalculator interestCalc = new InterestAlignmentCalculator();
        OrientationFitCalculator orientationCalc = new OrientationFitCalculator();
        EducationAlignmentCalculator educationCalc = new EducationAlignmentCalculator();
        ExperienceRelevanceCalculator experienceCalc = new ExperienceRelevanceCalculator();
        ConfidenceCalculator confidenceCalc = new ConfidenceCalculator();
        CareerRecommendationExplainer explainer = new CareerRecommendationExplainer();

        engine = new CareerMatchingEngineV5(
                skillCalc, interestCalc, orientationCalc, educationCalc, experienceCalc, confidenceCalc, explainer
        );

        cloudDevOpsCareer = createCloudDevOpsCareer();
        dataScientistCareer = createDataScientistCareer();
    }

    @Test
    @DisplayName("CASE 1: Strong skill fit + strong interest + relevant education + relevant experience")
    void testCase1_StrongAllEvidence() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();
        User user = User.builder()
                .id("u-1")
                .degreeLevel("Bachelor's Degree")
                .majorFieldOfStudy("Computer Science")
                .currentJobTitle("DevOps Engineer")
                .currentIndustry("Cloud Computing")
                .experienceYears(4)
                .relevantExperienceYears(4)
                .build();

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(user)
                .userSkillMap(Map.of("linux", 4, "docker", 4, "aws", 4, "ci-cd", 4))
                .interestDomains(Set.of("Cloud & Infrastructure"))
                .careerPreferences(Map.of(cloudDevOpsCareer.getId(), CareerPreference.INTERESTED))
                .orientationScores(Map.of("SYSTEMS", 90.0, "STRUCTURED_EXECUTION", 85.0))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.getFitScore()).isGreaterThanOrEqualTo(85);
        assertThat(result.getFitLabel()).isEqualTo("STRONG FIT");
        assertThat(result.getConfidence()).isEqualTo("HIGH");
        assertThat(result.getConfidenceLabel()).isEqualTo("High Confidence");
        assertThat(result.getRecommendationLevel()).isEqualTo("STRONG_MATCH");
        assertThat(result.getStrengths()).isNotEmpty();
        assertThat(result.getAlgorithmVersion()).isEqualTo("Deterministic Algorithm v5.0");
    }

    @Test
    @DisplayName("CASE 2: Strong skills + weak interest")
    void testCase2_StrongSkillsWeakInterest() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();
        User user = User.builder().id("u-2").build();

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(user)
                .userSkillMap(Map.of("linux", 5, "docker", 5, "aws", 5, "ci-cd", 5))
                .interestDomains(Set.of("Design & Creative")) // outside domain
                .careerPreferences(Map.of()) // no preference
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.getDimensionScores().get("Skill Fit")).isEqualTo(100.0);
        assertThat(result.getDimensionScores().get("Interest Alignment")).isLessThan(50.0);
        assertThat(result.getFitScore()).isLessThan(100);
    }

    @Test
    @DisplayName("CASE 3: Strong interest + weak skills")
    void testCase3_StrongInterestWeakSkills() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();
        User user = User.builder().id("u-3").build();

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(user)
                .userSkillMap(Map.of("linux", 1, "docker", 1))
                .interestDomains(Set.of("Cloud & Infrastructure"))
                .careerPreferences(Map.of(cloudDevOpsCareer.getId(), CareerPreference.INTERESTED))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.getDimensionScores().get("Interest Alignment")).isEqualTo(100.0);
        assertThat(result.getDimensionScores().get("Skill Fit")).isLessThan(50.0);
        assertThat(result.getGaps()).isNotEmpty();
    }

    @Test
    @DisplayName("CASE 4: Relevant education + no experience")
    void testCase4_RelevantEducationNoExperience() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();
        User user = User.builder()
                .id("u-4")
                .degreeLevel("Bachelor's Degree")
                .majorFieldOfStudy("Computer Science")
                .build(); // No job title, no experience years

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(user)
                .userSkillMap(Map.of("linux", 3))
                .interestDomains(Set.of("Cloud & Infrastructure"))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.getDimensionScores().get("Education Alignment")).isGreaterThanOrEqualTo(90.0);
        assertThat(result.getDimensionScores().get("Experience Relevance")).isEqualTo(0.0);
        // Experience is not penalized as negative; confidence reflects missing dimension
        assertThat(result.getConfidence()).isNotEqualTo("HIGH");
    }

    @Test
    @DisplayName("CASE 5: Relevant experience + unrelated education")
    void testCase5_RelevantExperienceUnrelatedEducation() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();
        User user = User.builder()
                .id("u-5")
                .degreeLevel("Bachelor's Degree")
                .majorFieldOfStudy("History") // Unrelated accredited higher ed
                .currentJobTitle("Site Reliability Engineer")
                .experienceYears(5)
                .relevantExperienceYears(5)
                .build();

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(user)
                .userSkillMap(Map.of("linux", 4, "docker", 4))
                .interestDomains(Set.of("Cloud & Infrastructure"))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.getDimensionScores().get("Experience Relevance")).isGreaterThanOrEqualTo(90.0);
        // Unrelated degree does NOT produce 0, provides baseline academic completion (55-60)
        assertThat(result.getDimensionScores().get("Education Alignment")).isBetween(50.0, 70.0);
        assertThat(result.getFitScore()).isGreaterThan(70);
    }

    @Test
    @DisplayName("CASE 6: Unassessed skills do not reduce demonstrated score")
    void testCase6_UnassessedSkills() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();

        // 4 skills required. User only assessed 1 skill (linux = 4/4)
        Map<String, Integer> skillsWithNulls = new HashMap<>();
        skillsWithNulls.put("linux", 4);
        skillsWithNulls.put("docker", null); // unassessed
        skillsWithNulls.put("aws", null);    // unassessed
        skillsWithNulls.put("ci-cd", null);  // unassessed

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(User.builder().id("u-6").build())
                .userSkillMap(skillsWithNulls)
                .interestDomains(Set.of("Cloud & Infrastructure"))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        // Demonstrated score on assessed skills is 100%
        assertThat(result.getDimensionScores().get("Skill Fit")).isEqualTo(100.0);
        // But skill coverage is only 25% (1 of 4 assessed)
        assertThat(result.getSkillCoverage()).isEqualTo(25.0);
        // Which keeps confidence LOW
        assertThat(result.getConfidence()).isEqualTo("LOW");
    }

    @Test
    @DisplayName("CASE 7: Explicit skill level 0 is treated as zero proficiency (negative evidence)")
    void testCase7_ExplicitZeroSkillLevel() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();

        // User explicitly self-assessed level 0
        Map<String, Integer> skillsWithExplicitZero = Map.of(
                "linux", 0,
                "docker", 0,
                "aws", 0,
                "ci-cd", 0
        );

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(User.builder().id("u-7").build())
                .userSkillMap(skillsWithExplicitZero)
                .interestDomains(Set.of("Cloud & Infrastructure"))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.getDimensionScores().get("Skill Fit")).isEqualTo(0.0);
        assertThat(result.getSkillCoverage()).isEqualTo(100.0);
        assertThat(result.getAssessedSkillsCount()).isEqualTo(4);
    }

    @Test
    @DisplayName("CASE 8: NOT_FOR_ME career is excluded from recommendations")
    void testCase8_NotForMeExclusion() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();
        User user = User.builder().id("u-8").build();

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(user)
                .userSkillMap(Map.of("linux", 5, "docker", 5, "aws", 5, "ci-cd", 5))
                .interestDomains(Set.of("Cloud & Infrastructure"))
                .careerPreferences(Map.of(cloudDevOpsCareer.getId(), CareerPreference.NOT_FOR_ME))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.isExcluded()).isTrue();
        assertThat(result.getFitScore()).isEqualTo(0);
        assertThat(result.getRecommendationLevel()).isEqualTo("NOT_FOR_ME");
        assertThat(result.getFitReason()).contains("Not For Me");
    }

    @Test
    @DisplayName("CASE 9: MAYBE career provides moderate interest signal")
    void testCase9_MaybeCareer() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(User.builder().id("u-9").build())
                .careerPreferences(Map.of(cloudDevOpsCareer.getId(), CareerPreference.MAYBE))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.getDimensionScores().get("Interest Alignment")).isEqualTo(60.0);
        assertThat(result.isExcluded()).isFalse();
    }

    @Test
    @DisplayName("CASE 10: INTERESTED career provides strong positive interest signal")
    void testCase10_InterestedCareer() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(User.builder().id("u-10").build())
                .careerPreferences(Map.of(cloudDevOpsCareer.getId(), CareerPreference.INTERESTED))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.getDimensionScores().get("Interest Alignment")).isEqualTo(100.0);
        assertThat(result.isExcluded()).isFalse();
    }

    @Test
    @DisplayName("CASE 11: Target career differs from top-ranked career")
    void testCase11_TargetDiffersFromTopRanked() {
        CareerMatchingProfile devOpsProfile = createCloudDevOpsProfile();
        CareerMatchingProfile dsProfile = createDataScientistProfile();

        // User has all Cloud & DevOps skills & experience, but set target = Data Scientist
        User user = User.builder()
                .id("u-11")
                .degreeLevel("Bachelor's Degree")
                .majorFieldOfStudy("Computer Science")
                .currentJobTitle("DevOps Engineer")
                .experienceYears(5)
                .build();

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(user)
                .userSkillMap(Map.of("linux", 4, "docker", 4, "aws", 4, "ci-cd", 4)) // Cloud skills, not data skills
                .interestDomains(Set.of("Cloud & Infrastructure"))
                .careerPreferences(Map.of(
                        dataScientistCareer.getId(), CareerPreference.INTERESTED, // User chose data scientist as preference
                        cloudDevOpsCareer.getId(), CareerPreference.MAYBE
                ))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 devOpsResult = engine.matchCareer(devOpsProfile, evidence);
        CareerMatchingEngineV5.CareerFitResultV5 dsResult = engine.matchCareer(dsProfile, evidence);

        List<CareerMatchingEngineV5.CareerFitResultV5> ranked = engine.rank(List.of(dsResult, devOpsResult));

        // DevOps ranks first on fit despite Data Science being user preference!
        assertThat(ranked.get(0).getCareerId()).isEqualTo(cloudDevOpsCareer.getId());
        assertThat(ranked.get(1).getCareerId()).isEqualTo(dataScientistCareer.getId());
    }

    @Test
    @DisplayName("CASE 12: Sparse user profile produces LOW confidence")
    void testCase12_SparseProfile() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();

        // Only 1 interest domain, nothing else
        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(User.builder().id("u-12").build())
                .interestDomains(Set.of("Cloud & Infrastructure"))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.getConfidence()).isEqualTo("LOW");
        assertThat(result.getConfidenceLabel()).isEqualTo("Low Confidence");
        assertThat(result.getEvidenceCoverage()).isLessThan(30.0);
    }

    @Test
    @DisplayName("CASE 13: No evidence / new user produces INSUFFICIENT_EVIDENCE")
    void testCase13_NoEvidence() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(User.builder().id("u-13").build())
                .build(); // completely empty

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.getFitScore()).isEqualTo(0);
        assertThat(result.getConfidence()).isEqualTo("INSUFFICIENT_EVIDENCE");
        assertThat(result.getRecommendationLevel()).isEqualTo("INSUFFICIENT_EVIDENCE");
        assertThat(result.getFitReason()).contains("Insufficient profile evidence");
    }

    @Test
    @DisplayName("CASE 14: Strong orientation alignment reflects in score and explanation")
    void testCase14_StrongOrientationAlignment() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(User.builder().id("u-14").build())
                .orientationScores(Map.of("SYSTEMS", 95.0, "STRUCTURED_EXECUTION", 90.0))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.getDimensionScores().get("Work Orientation Fit")).isGreaterThanOrEqualTo(90.0);
        assertThat(result.getDimensionExplanations().get("Work Orientation Fit")).contains("Strong alignment");
    }

    @Test
    @DisplayName("CASE 15: Strong orientation mismatch reflects in lower orientation score")
    void testCase15_StrongOrientationMismatch() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();

        // User scored very low in SYSTEMS and STRUCTURED_EXECUTION
        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(User.builder().id("u-15").build())
                .orientationScores(Map.of("SYSTEMS", 15.0, "STRUCTURED_EXECUTION", 10.0))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.getDimensionScores().get("Work Orientation Fit")).isLessThan(50.0);
    }

    @Test
    @DisplayName("CASE 16: Education field partially relevant (TRANSFERABLE) gets proportional score")
    void testCase16_PartiallyRelevantEducation() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();

        // Cybersecurity is TRANSFERABLE (0.85) for Cloud / DevOps
        User user = User.builder()
                .id("u-16")
                .degreeLevel("Bachelor's Degree")
                .majorFieldOfStudy("Cybersecurity")
                .build();

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(user)
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.getDimensionScores().get("Education Alignment")).isBetween(85.0, 95.0);
        assertThat(result.getDimensionExplanations().get("Education Alignment")).contains("transferable");
    }

    @Test
    @DisplayName("CASE 17: Transferable experience maps properly (Systems Administrator -> Cloud / DevOps)")
    void testCase17_TransferableExperience() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();

        User user = User.builder()
                .id("u-17")
                .currentJobTitle("Systems Administrator") // Transferable role (0.85)
                .experienceYears(3)
                .relevantExperienceYears(2)
                .build();

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(user)
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.getDimensionScores().get("Experience Relevance")).isGreaterThanOrEqualTo(75.0);
        assertThat(result.getDimensionExplanations().get("Experience Relevance")).contains("Systems Administrator");
    }

    @Test
    @DisplayName("CASE 18: Missing one evidence dimension renormalizes without artificial penalty")
    void testCase18_MissingOneDimension() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();

        // Has Skills, Interest, Orientation, Education. Missing Experience.
        User user = User.builder()
                .id("u-18")
                .degreeLevel("Bachelor's Degree")
                .majorFieldOfStudy("Computer Science")
                .build(); // No experience recorded

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(user)
                .userSkillMap(Map.of("linux", 4, "docker", 4, "aws", 4, "ci-cd", 4))
                .interestDomains(Set.of("Cloud & Infrastructure"))
                .orientationScores(Map.of("SYSTEMS", 90.0, "STRUCTURED_EXECUTION", 80.0))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        // Score renormalizes across 4 active dimensions (skills 100, interest 100, orientation ~100, edu ~100)
        assertThat(result.getFitScore()).isGreaterThanOrEqualTo(90);
        // Confidence reasons reflect that experience is missing
        assertThat(result.getConfidenceReasons()).noneMatch(r -> r.contains("Professional work experience recorded"));
    }

    @Test
    @DisplayName("CASE 19: Missing several evidence dimensions reduces confidence but maintains calibrated fit")
    void testCase19_MissingSeveralDimensions() {
        CareerMatchingProfile profile = createCloudDevOpsProfile();

        // Has only Skills and Interest (missing Orientation, Education, Experience)
        User user = User.builder().id("u-19").build();

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(user)
                .userSkillMap(Map.of("linux", 4, "docker", 4, "aws", 4, "ci-cd", 4))
                .interestDomains(Set.of("Cloud & Infrastructure"))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 result = engine.matchCareer(profile, evidence);

        assertThat(result.getFitScore()).isEqualTo(100);
        assertThat(result.getConfidence()).isEqualTo("MEDIUM");
        assertThat(result.getEvidenceCoverage()).isBetween(50.0, 60.0);
    }

    @Test
    @DisplayName("CASE 20: Stable tie-breaking when two careers have equal fit scores")
    void testCase20_StableTieBreaking() {
        CareerMatchingProfile devOpsProfile = createCloudDevOpsProfile();
        CareerMatchingProfile dsProfile = createDataScientistProfile();

        // User with neutral evidence producing identical 50 fit score for both careers
        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(User.builder().id("u-20").build())
                .interestDomains(Set.of()) // No domains
                .careerPreferences(Map.of(
                        cloudDevOpsCareer.getId(), CareerPreference.MAYBE,
                        dataScientistCareer.getId(), CareerPreference.MAYBE
                ))
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 r1 = engine.matchCareer(devOpsProfile, evidence);
        CareerMatchingEngineV5.CareerFitResultV5 r2 = engine.matchCareer(dsProfile, evidence);

        assertThat(r1.getFitScore()).isEqualTo(r2.getFitScore());

        // Test ranking in order 1
        List<CareerMatchingEngineV5.CareerFitResultV5> rank1 = engine.rank(List.of(r1, r2));
        // Test ranking in reverse order 2
        List<CareerMatchingEngineV5.CareerFitResultV5> rank2 = engine.rank(List.of(r2, r1));

        // Alphabetical tie-breaker: "cloud-devops-engineer" < "data-scientist"
        assertThat(rank1.get(0).getCareerId()).isEqualTo("cloud-devops-engineer");
        assertThat(rank2.get(0).getCareerId()).isEqualTo("cloud-devops-engineer");
        assertThat(rank1.get(0).getCareerId()).isEqualTo(rank2.get(0).getCareerId());
    }

    // -------------------------------------------------------------------------
    // Test Fixtures
    // -------------------------------------------------------------------------
    private Career createCloudDevOpsCareer() {
        Skill linux = Skill.builder().id("linux").name("Linux").build();
        Skill docker = Skill.builder().id("docker").name("Docker").build();
        Skill aws = Skill.builder().id("aws").name("AWS").build();
        Skill cicd = Skill.builder().id("ci-cd").name("CI/CD").build();

        List<CareerSkillRequirement> reqs = List.of(
                CareerSkillRequirement.builder().id("r-1").skill(linux).requiredLevel(4).isEssential(true).build(),
                CareerSkillRequirement.builder().id("r-2").skill(docker).requiredLevel(3).isEssential(true).build(),
                CareerSkillRequirement.builder().id("r-3").skill(aws).requiredLevel(3).isEssential(false).build(),
                CareerSkillRequirement.builder().id("r-4").skill(cicd).requiredLevel(3).isEssential(false).build()
        );

        return Career.builder()
                .id("cloud-devops-engineer")
                .title("Cloud / DevOps Engineer")
                .category("Cloud & Infrastructure")
                .typicalRoles(List.of("Cloud Engineer", "DevOps Engineer", "Platform Engineer"))
                .requiredSkills(reqs)
                .build();
    }

    private Career createDataScientistCareer() {
        Skill python = Skill.builder().id("python").name("Python").build();
        Skill stats = Skill.builder().id("stats").name("Statistics").build();

        List<CareerSkillRequirement> reqs = List.of(
                CareerSkillRequirement.builder().id("r-ds1").skill(python).requiredLevel(4).isEssential(true).build(),
                CareerSkillRequirement.builder().id("r-ds2").skill(stats).requiredLevel(4).isEssential(true).build()
        );

        return Career.builder()
                .id("data-scientist")
                .title("Data Scientist")
                .category("AI & Machine Learning")
                .typicalRoles(List.of("Data Scientist", "Machine Learning Researcher"))
                .requiredSkills(reqs)
                .build();
    }

    private CareerMatchingProfile createCloudDevOpsProfile() {
        List<CareerOrientationProfile> cop = List.of(
                CareerOrientationProfile.builder().career(cloudDevOpsCareer).dimension("SYSTEMS").expectedScore(90.0).importanceWeight(1.5).build(),
                CareerOrientationProfile.builder().career(cloudDevOpsCareer).dimension("STRUCTURED_EXECUTION").expectedScore(80.0).importanceWeight(1.3).build()
        );

        List<CareerEducationProfile> cep = List.of(
                CareerEducationProfile.builder().career(cloudDevOpsCareer).fieldOfStudy("Computer Science").relevanceTier("PRIMARY").relevanceScore(1.0).build(),
                CareerEducationProfile.builder().career(cloudDevOpsCareer).fieldOfStudy("Cybersecurity").relevanceTier("TRANSFERABLE").relevanceScore(0.85).build()
        );

        List<CareerTransferableRole> ctr = List.of(
                CareerTransferableRole.builder().career(cloudDevOpsCareer).roleTitle("Systems Administrator").relevanceScore(0.85).transferRationale("Strong operational systems foundation").build(),
                CareerTransferableRole.builder().career(cloudDevOpsCareer).roleTitle("Site Reliability Engineer").relevanceScore(0.95).transferRationale("Aligned reliability experience").build()
        );

        return CareerMatchingProfile.builder()
                .career(cloudDevOpsCareer)
                .orientationProfiles(cop)
                .educationProfiles(cep)
                .transferableRoles(ctr)
                .build();
    }

    private CareerMatchingProfile createDataScientistProfile() {
        List<CareerOrientationProfile> cop = List.of(
                CareerOrientationProfile.builder().career(dataScientistCareer).dimension("ANALYTICAL").expectedScore(90.0).importanceWeight(1.5).build(),
                CareerOrientationProfile.builder().career(dataScientistCareer).dimension("EXPLORATORY").expectedScore(80.0).importanceWeight(1.3).build()
        );

        List<CareerEducationProfile> cep = List.of(
                CareerEducationProfile.builder().career(dataScientistCareer).fieldOfStudy("Data Science").relevanceTier("PRIMARY").relevanceScore(1.0).build(),
                CareerEducationProfile.builder().career(dataScientistCareer).fieldOfStudy("Statistics").relevanceTier("PRIMARY").relevanceScore(1.0).build()
        );

        List<CareerTransferableRole> ctr = List.of(
                CareerTransferableRole.builder().career(dataScientistCareer).roleTitle("Data Analyst").relevanceScore(0.80).transferRationale("Statistical foundation").build()
        );

        return CareerMatchingProfile.builder()
                .career(dataScientistCareer)
                .orientationProfiles(cop)
                .educationProfiles(cep)
                .transferableRoles(ctr)
                .build();
    }

    @Test
    @DisplayName("Authoritative Thresholds: Verifies V5 constants and isRecommended boundary")
    void testAuthoritativeThresholdsAndRecommendedBoundary() {
        assertThat(CareerMatchingEngineV5.THRESHOLD_STRONG_FIT).isEqualTo(80);
        assertThat(CareerMatchingEngineV5.THRESHOLD_GOOD_FIT).isEqualTo(65);
        assertThat(CareerMatchingEngineV5.THRESHOLD_POSSIBLE_FIT).isEqualTo(50);

        // Verification of isRecommended() predicate using THRESHOLD_POSSIBLE_FIT (50)
        CareerMatchingEngineV5.CareerFitResultV5 recommendedResult = CareerMatchingEngineV5.CareerFitResultV5.builder()
                .fitScore(50)
                .isExcluded(false)
                .build();
        assertThat(recommendedResult.isRecommended()).isTrue();

        CareerMatchingEngineV5.CareerFitResultV5 belowThresholdResult = CareerMatchingEngineV5.CareerFitResultV5.builder()
                .fitScore(49)
                .isExcluded(false)
                .build();
        assertThat(belowThresholdResult.isRecommended()).isFalse();

        CareerMatchingEngineV5.CareerFitResultV5 excludedResult = CareerMatchingEngineV5.CareerFitResultV5.builder()
                .fitScore(85)
                .isExcluded(true)
                .build();
        assertThat(excludedResult.isRecommended()).isFalse();
    }
}
