package com.skillpilot.service.demo;

import com.skillpilot.dto.response.CareerRoadmapResponse;
import com.skillpilot.entity.*;
import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.repository.*;
import com.skillpilot.service.RoadmapService;
import com.skillpilot.service.TargetCareerService;
import com.skillpilot.service.assessment.StudentEvidenceService;
import com.skillpilot.service.guidance.Phase4GuidanceEvaluationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Idempotent local-development seeder that creates 10 realistic synthetic STUDENT demo accounts
 * using SkillPilot's authoritative services (BCrypt, Phase 3 evidence, Phase 4 evaluations, RoadmapService).
 *
 * Safety invariants:
 * - Never modifies existing admin or non-demo user accounts.
 * - Uses reserved {@code @example.test} email domain only.
 * - Never assigns ADMIN role.
 * - Never marks synthetic self-reported evidence as VERIFIED.
 * - Skips accounts that already exist (idempotent).
 * - Writes generated plaintext credentials ONLY to ignored local-data/ directory.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DemoStudentSeederService {

    public static final String DEMO_EMAIL_DOMAIN = "@example.test";
    private static final String PW_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final CareerRepository careerRepository;
    private final CareerSkillRequirementRepository requirementRepository;
    private final RoadmapRepository roadmapRepository;
    private final StudentEvidenceService evidenceService;
    private final TargetCareerService targetCareerService;
    private final Phase4GuidanceEvaluationService evaluationService;
    private final RoadmapService roadmapService;
    private final PasswordEncoder passwordEncoder;

    public record DemoPersona(
            String id,
            String name,
            String email,
            String major,
            String degreeLevel,
            int academicYear,
            int experienceYears,
            String employmentStatus,
            String targetCareerId,
            int durationMonths,
            int weeklyHours,
            String desiredLevel,
            String personalInstructions,
            int[] proficiencyPattern // applied cyclically to real career-required skills; null-skip handled by pattern length
    ) {}

    public record SeededStudentReport(
            String name,
            String email,
            String targetCareerId,
            String targetCareerTitle,
            boolean created,
            int evidenceCount,
            int durationMonths,
            int weeklyHours,
            String feasibilityStatus,
            int phaseCount,
            String generatedPassword // ONLY written to local-data/, never logged or returned in API
    ) {}

    public List<DemoPersona> personas() {
        return List.of(
                new DemoPersona("demo-student-01", "Nethmi Perera", "nethmi.frontend@example.test",
                        "Computer Science", "BSc (Hons)", 2, 0, "Student",
                        "frontend-developer", 6, 10, "INTERMEDIATE",
                        "Focus on responsive layouts and accessible UI fundamentals with small weekly projects.",
                        new int[]{1, 2, 1, 1}),
                new DemoPersona("demo-student-02", "Kasun Jayawardena", "kasun.backend@example.test",
                        "Software Engineering", "BSc (Hons)", 3, 1, "Part-time Developer",
                        "backend-developer", 3, 20, "ADVANCED",
                        "Emphasize REST API design, database indexing, and production debugging.",
                        new int[]{3, 2, 3, 2, 1}),
                new DemoPersona("demo-student-03", "Dilini Fernando", "dilini.data@example.test",
                        "Data Science", "BSc (Hons)", 3, 0, "Student",
                        "data-analyst", 6, 12, "INTERMEDIATE",
                        "Build practical SQL reporting and visualization skills step by step.",
                        new int[]{2, 2, 1, 3, 1}),
                new DemoPersona("demo-student-04", "Ravindu Silva", "ravindu.ml@example.test",
                        "Artificial Intelligence", "BSc (Hons)", 4, 1, "Research Assistant",
                        "machine-learning-engineer", 12, 15, "VERY_ADVANCED",
                        "Balance math foundations with applied model evaluation and deployment.",
                        new int[]{3, 2, 2, 1, 1}),
                new DemoPersona("demo-student-05", "Amaya Wijesinghe", "amaya.uiux@example.test",
                        "Interactive Media", "BSc", 2, 0, "Student",
                        "ui-ux-designer", 6, 8, "INTERMEDIATE",
                        "Prioritize usability testing, design consistency, and portfolio case studies.",
                        new int[]{2, 3, 1, 2}),
                new DemoPersona("demo-student-06", "Tharindu Bandara", "tharindu.devops@example.test",
                        "Information Systems", "BSc (Hons)", 3, 1, "IT Support Intern",
                        "cloud-devops-engineer", 6, 14, "ADVANCED",
                        "Focus on Linux, CI/CD pipelines, containerization, and reliability basics.",
                        new int[]{2, 1, 2, 3, 1}),
                new DemoPersona("demo-student-07", "Ishara Gunasekara", "ishara.security@example.test",
                        "Cybersecurity", "BSc (Hons)", 3, 0, "Student",
                        "cybersecurity-analyst", 12, 12, "ADVANCED",
                        "Strengthen networking fundamentals before moving into threat analysis.",
                        new int[]{2, 2, 1, 1, 2}),
                new DemoPersona("demo-student-08", "Sahan Wickramasinghe", "sahan.qa@example.test",
                        "Software Engineering", "BSc (Hons)", 2, 0, "Student",
                        "software-qa-analyst-tester", 3, 16, "INTERMEDIATE",
                        "Build strong test-case design, bug reporting, and automated regression habits.",
                        new int[]{2, 1, 2, 1}),
                new DemoPersona("demo-student-09", "Oshadi Ratnayake", "oshadi.mobile@example.test",
                        "Computer Science", "BSc (Hons)", 4, 0, "Student",
                        "software-engineer", 6, 22, "ADVANCED",
                        "Aiming toward mobile application engineering; build core software engineering, API, and UI architecture skills.",
                        new int[]{3, 2, 2, 1, 2}),
                new DemoPersona("demo-student-10", "Nuwan Dissanayake", "nuwan.db@example.test",
                        "Information Technology", "BSc (Hons)", 4, 2, "Junior Systems Associate",
                        "database-architect", 12, 6, "BEGINNER",
                        "Steady part-time pace focused on schema design, query tuning, and data governance.",
                        new int[]{3, 3, 2, 1, 2})
        );
    }

    public List<SeededStudentReport> seedAll(Path credentialsOutputPath) {
        List<SeededStudentReport> reports = new ArrayList<>();
        List<String> credentialLines = new ArrayList<>();
        credentialLines.add("# SkillPilot Local Demo Student Credentials (DO NOT COMMIT)");
        credentialLines.add("# Generated: " + LocalDateTime.now());
        credentialLines.add("");

        for (DemoPersona p : personas()) {
            Optional<User> existing = userRepository.findByEmail(p.email());
            if (existing.isPresent()) {
                User existingUser = existing.get();
                boolean hasTarget = false;
                try {
                    hasTarget = targetCareerService.getTargetCareer(existingUser.getId()) != null;
                } catch (Exception ignored) {}
                boolean hasRoadmap = !roadmapRepository.findByUserIdOrderByCreatedAtDesc(existingUser.getId()).isEmpty();
                if (!hasTarget || !hasRoadmap) {
                    log.info("Completing target career and/or roadmap for demo student: {}", p.email());
                    Career career = careerRepository.findById(p.targetCareerId()).orElse(null);
                    if (career != null && Boolean.TRUE.equals(career.getIsActive())) {
                        if (!hasTarget) {
                            targetCareerService.setTargetCareer(existingUser.getId(), career.getId(), "MANUAL_CATALOGUE", null);
                            try { evaluationService.evaluateAllActiveCareers(existingUser.getId()); } catch (Exception ignored) {}
                        }
                        String feas = "UNKNOWN";
                        int ph = 0;
                        if (!hasRoadmap) {
                            try {
                                CareerRoadmapResponse rm = roadmapService.generateAndPersistRoadmap(
                                        existingUser.getId(), p.durationMonths(), p.weeklyHours(),
                                        new BigDecimal("0.85"), p.desiredLevel(), p.personalInstructions());
                                feas = rm.getFeasibilityStatus() != null ? rm.getFeasibilityStatus() : "GENERATED";
                                ph = rm.getPhases() != null ? rm.getPhases().size() : 0;
                                log.info("Generated roadmap for {}: feasibility={}, phases={}", p.email(), feas, ph);
                            } catch (Exception e) {
                                log.warn("Roadmap generation failed for {}: {}", p.email(), e.getMessage());
                            }
                        }
                        reports.add(new SeededStudentReport(p.name(), p.email(), p.targetCareerId(), career.getTitle(),
                                false, 0, p.durationMonths(), p.weeklyHours(), feas, ph, null));
                        continue;
                    }
                }
                log.info("Demo student already exists (skipping idempotently): {}", p.email());
                String title = careerRepository.findById(p.targetCareerId())
                        .map(Career::getTitle).orElse(p.targetCareerId());
                reports.add(new SeededStudentReport(
                        p.name(), p.email(), p.targetCareerId(), title,
                        false, 0, p.durationMonths(), p.weeklyHours(), "EXISTING", 0, null));
                continue;
            }

            Career career = careerRepository.findById(p.targetCareerId()).orElse(null);
            if (career == null || !Boolean.TRUE.equals(career.getIsActive())) {
                log.warn("Skipping demo student {} — target career {} not found/active", p.email(), p.targetCareerId());
                continue;
            }

            String rawPassword = generateStrongPassword(16);
            User user = User.builder()
                    .id(p.id())
                    .name(p.name())
                    .email(p.email())
                    .passwordHash(passwordEncoder.encode(rawPassword))
                    .role(UserRole.STUDENT)
                    .isVerified(true)
                    .isActive(true)
                    .title(p.major() + " Student")
                    .education(p.degreeLevel() + " in " + p.major())
                    .institutionName("SkillPilot Demo University")
                    .degreeLevel(p.degreeLevel())
                    .majorFieldOfStudy(p.major())
                    .academicYear(p.academicYear())
                    .graduationYear(2026 + Math.max(0, 4 - p.academicYear()))
                    .educationStatus("IN_PROGRESS")
                    .experienceYears(p.experienceYears())
                    .relevantExperienceYears(p.experienceYears())
                    .employmentStatus(p.employmentStatus())
                    .preferredRoadmapDuration(p.durationMonths())
                    .weeklyHoursAvailable(p.weeklyHours())
                    .build();
            userRepository.saveAndFlush(user);

            // Create realistic UNVERIFIED SELF_REPORT evidence for a subset of canonical career skills
            // (deliberately leaves remaining skills unassessed so NULL != 0 is preserved!)
            List<CareerSkillRequirement> reqs = requirementRepository.findByCareerId(career.getId());
            int evidenceCount = 0;
            int maxToSeed = Math.min(p.proficiencyPattern().length, Math.max(0, reqs.size() - 1));
            for (int i = 0; i < maxToSeed; i++) {
                Skill skill = reqs.get(i).getSkill();
                if (skill == null || !Boolean.TRUE.equals(skill.getIsActive())) continue;
                int level = p.proficiencyPattern()[i];
                evidenceService.create(
                        user.getId(),
                        skill.getId(),
                        level,
                        AssessmentEnums.SkillEvidenceSource.SELF_REPORT,
                        "Academic coursework & self-assessment: " + skill.getName(),
                        "Synthetic demo self-reported skill level (" + level + "/5) for " + p.major() + " persona.",
                        null,
                        "SkillPilot Demo University",
                        LocalDate.now().minusDays(15 + (i * 7L))
                );
                evidenceCount++;
            }

            // Authoritative target career + Phase 4 evaluations + RoadmapService generation
            targetCareerService.setTargetCareer(user.getId(), career.getId(), "MANUAL_CATALOGUE", null);
            try {
                evaluationService.evaluateAllActiveCareers(user.getId());
            } catch (Exception e) {
                log.warn("Phase 4 evaluation skipped for {}: {}", p.email(), e.getMessage());
            }

            String feasibility = "UNKNOWN";
            int phases = 0;
            try {
                CareerRoadmapResponse roadmap = roadmapService.generateAndPersistRoadmap(
                        user.getId(),
                        p.durationMonths(),
                        p.weeklyHours(),
                        new BigDecimal("0.85"),
                        p.desiredLevel(),
                        p.personalInstructions()
                );
                feasibility = roadmap.getFeasibilityStatus() != null ? roadmap.getFeasibilityStatus() : "GENERATED";
                phases = roadmap.getPhases() != null ? roadmap.getPhases().size() : 0;
            } catch (Exception e) {
                log.warn("Roadmap generation failed for {}: {}", p.email(), e.getMessage());
            }

            credentialLines.add(String.format("%s | %s | %s | ACTIVE | %s",
                    p.name(), p.email(), career.getTitle(), rawPassword));
            reports.add(new SeededStudentReport(
                    p.name(), p.email(), career.getId(), career.getTitle(),
                    true, evidenceCount, p.durationMonths(), p.weeklyHours(), feasibility, phases, rawPassword));
            log.info("Seeded demo student: {} -> {} (evidence={}, duration={}m, weekly={}h, feasibility={}, phases={})",
                    p.email(), career.getId(), evidenceCount, p.durationMonths(), p.weeklyHours(), feasibility, phases);
        }

        if (credentialsOutputPath != null && credentialLines.size() > 3) {
            try {
                Files.createDirectories(credentialsOutputPath.getParent());
                Files.write(credentialsOutputPath, credentialLines, StandardCharsets.UTF_8);
                log.info("Wrote local demo credentials file to {}", credentialsOutputPath.toAbsolutePath());
            } catch (Exception e) {
                log.warn("Could not write demo credentials file: {}", e.getMessage());
            }
        }
        return reports;
    }

    private String generateStrongPassword(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.append(PW_CHARS.charAt(RANDOM.nextInt(PW_CHARS.length())));
        }
        return sb.toString();
    }
}
