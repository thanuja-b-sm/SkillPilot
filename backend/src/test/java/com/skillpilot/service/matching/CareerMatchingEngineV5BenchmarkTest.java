package com.skillpilot.service.matching;

import com.skillpilot.entity.Career;
import com.skillpilot.entity.CareerSkillRequirement;
import com.skillpilot.entity.Skill;
import com.skillpilot.entity.User;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class CareerMatchingEngineV5BenchmarkTest {

    private static final List<String> TEN_DEMO_CAREERS = List.of(
            "software-engineer",
            "backend-developer",
            "frontend-developer",
            "data-analyst",
            "data-scientist",
            "data-engineer",
            "machine-learning-engineer",
            "cloud-devops-engineer",
            "cybersecurity-analyst",
            "ai-solutions-engineer"
    );

    private final CareerMatchingEngineV5 engine = new CareerMatchingEngineV5(
            new SkillFitCalculator(),
            new InterestAlignmentCalculator(),
            new OrientationFitCalculator(),
            new EducationAlignmentCalculator(),
            new ExperienceRelevanceCalculator(),
            new ConfidenceCalculator(),
            new CareerRecommendationExplainer()
    );

    @Test
    void producesDeterministicBoundedScoresAcrossTenDemoCareers() {
        Skill python = Skill.builder().id("python").name("Python").build();
        Skill sql = Skill.builder().id("sql").name("SQL").build();

        User user = User.builder()
                .id("bench-1")
                .degreeLevel("Bachelor's Degree")
                .majorFieldOfStudy("Computer Science")
                .experienceYears(2)
                .relevantExperienceYears(1)
                .currentJobTitle("Software Developer")
                .build();

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(user)
                .userSkillMap(Map.of("python", 4, "sql", 3))
                .interestDomains(Set.of("Engineering", "Data"))
                .orientationScores(Map.of("ANALYTICAL", 80.0, "SYSTEMS", 75.0))
                .careerPreferences(Collections.emptyMap())
                .build();

        List<CareerMatchingEngineV5.CareerFitResultV5> run1 = new ArrayList<>();
        List<CareerMatchingEngineV5.CareerFitResultV5> run2 = new ArrayList<>();

        for (String id : TEN_DEMO_CAREERS) {
            Career career = Career.builder().id(id).title(id).category("Software & Data").description("Demo role").build();
            career.setRequiredSkills(List.of(
                    CareerSkillRequirement.builder().career(career).skill(python).requiredLevel(4).isEssential(true).build(),
                    CareerSkillRequirement.builder().career(career).skill(sql).requiredLevel(3).isEssential(false).build()
            ));
            CareerMatchingProfile profile = CareerMatchingProfile.builder()
                    .career(career)
                    .build();

            run1.add(engine.matchCareer(profile, evidence));
            run2.add(engine.matchCareer(profile, evidence));
        }

        assertEquals(10, run1.size());
        for (int i = 0; i < 10; i++) {
            var a = run1.get(i);
            var b = run2.get(i);
            assertEquals(a.getFitScore(), b.getFitScore(), "Engine must be deterministic");
            assertEquals(a.getConfidence(), b.getConfidence());
            assertTrue(a.getFitScore() >= 0 && a.getFitScore() <= 100);
            assertTrue(a.getEvidenceCoverage() >= 0.0 && a.getEvidenceCoverage() <= 100.0);
        }
    }

    @Test
    void distinguishesUnassessedNullFromExplicitZeroSkillLevel() {
        Skill python = Skill.builder().id("python").name("Python").build();
        Career career = Career.builder().id("backend-developer").title("Backend Developer").category("Engineering").description("Demo").build();
        career.setRequiredSkills(List.of(
                CareerSkillRequirement.builder().career(career).skill(python).requiredLevel(4).isEssential(true).build()
        ));
        CareerMatchingProfile profile = CareerMatchingProfile.builder().career(career).build();

        UserCareerEvidence unassessed = UserCareerEvidence.builder()
                .user(User.builder().id("u-null").build())
                .userSkillMap(Collections.emptyMap())
                .build();

        UserCareerEvidence explicitZero = UserCareerEvidence.builder()
                .user(User.builder().id("u-zero").build())
                .userSkillMap(Map.of("python", 0))
                .build();

        var nullResult = engine.matchCareer(profile, unassessed);
        var zeroResult = engine.matchCareer(profile, explicitZero);

        assertEquals(0, nullResult.getAssessedSkillsCount());
        assertEquals(1, zeroResult.getAssessedSkillsCount());
        assertTrue(zeroResult.getEvidenceCoverage() >= nullResult.getEvidenceCoverage());
    }
}
