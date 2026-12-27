package com.skillpilot.service.matching;

import com.skillpilot.entity.*;
import com.skillpilot.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional(readOnly = true)
class V5RepresentativeProfilesValidationTest {

    @Autowired
    private CareerRepository careerRepository;
    @Autowired
    private CareerMatchingEngineV5 engine;

    private List<CareerMatchingProfile> loadAllDemoProfiles() {
        List<Career> careers = careerRepository.findAll().stream()
                .filter(c -> Boolean.TRUE.equals(c.getIsActive()))
                .filter(c -> "PRIMARY_DEMO".equals(c.getDemoScope()))
                .sorted(Comparator.comparing(Career::getId))
                .toList();
        assertEquals(10, careers.size());
        return careers.stream()
                .map(c -> CareerMatchingProfile.builder().career(c).build())
                .toList();
    }

    private List<CareerMatchingEngineV5.CareerFitResultV5> rank(UserCareerEvidence evidence) {
        return loadAllDemoProfiles().stream()
                .map(p -> engine.matchCareer(p, evidence))
                .sorted(Comparator.comparingInt(CareerMatchingEngineV5.CareerFitResultV5::getFitScore).reversed()
                        .thenComparing(CareerMatchingEngineV5.CareerFitResultV5::getCareerId))
                .toList();
    }

    private void printSummary(String label, List<CareerMatchingEngineV5.CareerFitResultV5> ranked) {
        String top3 = ranked.stream().limit(3)
                .map(r -> r.getCareerId() + "=" + r.getFitScore() + "(" + r.getConfidence() + ",cov=" + Math.round(r.getEvidenceCoverage()) + "%)")
                .collect(Collectors.joining(", "));
        String bottom = ranked.get(ranked.size() - 1).getCareerId() + "=" + ranked.get(ranked.size() - 1).getFitScore();
        System.out.println("PROFILE[" + label + "] TOP3=[" + top3 + "] BOTTOM=[" + bottom + "]");
    }

    @Test
    void validatesAllNineRepresentativeStudentProfilesAgainstRealDbCareers() {
        Map<String, UserCareerEvidence> profiles = new LinkedHashMap<>();

        // 1. Software-focused
        profiles.put("1_software", UserCareerEvidence.builder()
                .user(User.builder().id("p1").degreeLevel("Bachelor's Degree").majorFieldOfStudy("Computer Science")
                        .experienceYears(2).relevantExperienceYears(2).currentJobTitle("Software Developer").build())
                .userSkillMap(Map.of("java", 4, "git", 4, "rest-apis", 4, "databases-sql", 3, "testing", 3, "javascript", 3))
                .interestDomains(Set.of("Software Engineering"))
                .orientationScores(Map.of("SYSTEMS", 80.0, "ANALYTICAL", 70.0, "STRUCTURED_EXECUTION", 65.0))
                .build());

        // 2. Data science / analytics-focused
        profiles.put("2_data", UserCareerEvidence.builder()
                .user(User.builder().id("p2").degreeLevel("Master's Degree").majorFieldOfStudy("Data Science")
                        .experienceYears(2).relevantExperienceYears(2).currentJobTitle("Data Analyst").build())
                .userSkillMap(Map.of("python", 4, "databases-sql", 4, "statistics", 4, "data-analysis", 4, "machine-learning", 4))
                .interestDomains(Set.of("Data & AI"))
                .orientationScores(Map.of("ANALYTICAL", 90.0, "EXPLORATORY", 75.0))
                .build());

        // 3. Cloud / DevOps-focused
        profiles.put("3_cloud", UserCareerEvidence.builder()
                .user(User.builder().id("p3").degreeLevel("Bachelor's Degree").majorFieldOfStudy("Information Technology")
                        .experienceYears(3).relevantExperienceYears(3).currentJobTitle("DevOps Engineer").build())
                .userSkillMap(Map.of("docker", 4, "kubernetes", 4, "linux", 4, "aws", 4, "ci-cd", 4, "terraform", 3))
                .interestDomains(Set.of("Cloud & Infrastructure"))
                .orientationScores(Map.of("SYSTEMS", 90.0, "STRUCTURED_EXECUTION", 80.0))
                .build());

        // 4. Cybersecurity-focused
        profiles.put("4_security", UserCareerEvidence.builder()
                .user(User.builder().id("p4").degreeLevel("Bachelor's Degree").majorFieldOfStudy("Cybersecurity")
                        .experienceYears(2).relevantExperienceYears(2).currentJobTitle("SOC Analyst").build())
                .userSkillMap(Map.of("network-security", 4, "cybersecurity", 4, "linux", 4, "incident-response", 4, "siem", 3))
                .interestDomains(Set.of("Cybersecurity"))
                .orientationScores(Map.of("ANALYTICAL", 85.0, "STRUCTURED_EXECUTION", 80.0))
                .build());

        // 5. Balanced student
        profiles.put("5_balanced", UserCareerEvidence.builder()
                .user(User.builder().id("p5").degreeLevel("Bachelor's Degree").majorFieldOfStudy("Computer Science").experienceYears(1).build())
                .userSkillMap(Map.of("python", 3, "java", 3, "databases-sql", 3, "docker", 2, "linux", 2, "javascript", 3))
                .interestDomains(Set.of("Software Engineering", "Data & AI"))
                .orientationScores(Map.of("ANALYTICAL", 60.0, "SYSTEMS", 60.0, "CREATIVE", 55.0))
                .build());

        // 6. Incomplete assessment evidence
        profiles.put("6_incomplete", UserCareerEvidence.builder()
                .user(User.builder().id("p6").build())
                .userSkillMap(Collections.emptyMap())
                .interestDomains(Collections.emptySet())
                .orientationScores(Collections.emptyMap())
                .build());

        // 7. Conflicting answers & skills (Data skills, Cloud/Frontend orientation & interests)
        profiles.put("7_conflicting", UserCareerEvidence.builder()
                .user(User.builder().id("p7").degreeLevel("Bachelor's Degree").majorFieldOfStudy("Statistics").experienceYears(1).build())
                .userSkillMap(Map.of("python", 4, "statistics", 4, "machine-learning", 4, "data-analysis", 4))
                .interestDomains(Set.of("Web & Frontend"))
                .orientationScores(Map.of("CREATIVE", 90.0, "PEOPLE", 80.0))
                .build());

        // 8. Strong skills, weak orientation
        profiles.put("8_strong_skills_weak_orient", UserCareerEvidence.builder()
                .user(User.builder().id("p8").degreeLevel("Bachelor's Degree").majorFieldOfStudy("Computer Science").experienceYears(3).build())
                .userSkillMap(Map.of("docker", 5, "kubernetes", 5, "linux", 5, "aws", 5, "ci-cd", 5))
                .orientationScores(Map.of("PEOPLE", 90.0, "CREATIVE", 80.0))
                .build());

        // 9. Strong orientation, limited technical evidence
        profiles.put("9_strong_orient_weak_skills", UserCareerEvidence.builder()
                .user(User.builder().id("p9").build())
                .userSkillMap(Map.of("python", 1))
                .interestDomains(Set.of("Data & AI"))
                .orientationScores(Map.of("ANALYTICAL", 95.0, "EXPLORATORY", 90.0))
                .build());

        for (var entry : profiles.entrySet()) {
            var ranked = rank(entry.getValue());
            assertEquals(10, ranked.size());
            printSummary(entry.getKey(), ranked);

            // Invariants across every profile
            for (var r : ranked) {
                assertTrue(r.getFitScore() >= 0 && r.getFitScore() <= 100);
                assertTrue(r.getEvidenceCoverage() >= 0.0 && r.getEvidenceCoverage() <= 100.0);
                assertNotNull(r.getConfidence());
                assertNotNull(r.getFitReason());
            }
            // Determinism check
            var rankedAgain = rank(entry.getValue());
            assertEquals(
                    ranked.stream().map(CareerMatchingEngineV5.CareerFitResultV5::getFitScore).toList(),
                    rankedAgain.stream().map(CareerMatchingEngineV5.CareerFitResultV5::getFitScore).toList()
            );
        }

        // Incomplete profile must report INSUFFICIENT_EVIDENCE with 0% coverage, never fabricated HIGH confidence
        var incompleteTop = rank(profiles.get("6_incomplete")).get(0);
        assertEquals(0.0, incompleteTop.getEvidenceCoverage(), 0.01);
        assertEquals("INSUFFICIENT_EVIDENCE", incompleteTop.getConfidence());
    }
}
