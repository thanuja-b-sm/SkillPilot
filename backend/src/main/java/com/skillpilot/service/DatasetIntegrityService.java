package com.skillpilot.service;

import com.skillpilot.entity.*;
import com.skillpilot.repository.*;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class DatasetIntegrityService {

    private final CareerRepository careerRepository;
    private final SkillRepository skillRepository;
    private final SkillCategoryRepository skillCategoryRepository;
    private final CareerSkillRequirementRepository careerSkillRequirementRepository;
    private final SkillPrerequisiteRepository skillPrerequisiteRepository;
    private final CareerOrientationProfileRepository careerOrientationProfileRepository;
    private final CareerEducationProfileRepository careerEducationProfileRepository;
    private final CareerTransferableRoleRepository careerTransferableRoleRepository;
    private final QuestionRepository questionRepository;
    private final QuestionOptionRepository questionOptionRepository;
    private final QuestionSkillMappingRepository questionSkillMappingRepository;
    private final LearningResourceRepository learningResourceRepository;
    private final LearningResourceSkillRepository learningResourceSkillRepository;
    private final SkillDependencyService skillDependencyService;

    @Getter
    @Builder
    public static class IntegrityCheckResult {
        private final String category; // CAREERS, SKILLS, REQUIREMENTS, PREREQUISITES, ORIENTATION, EDUCATION, TRANSFERABLE_ROLES, QUESTIONNAIRE, RESOURCES
        private final String checkName;
        private final String status; // PASS, WARNING, ERROR
        private final String message;
        private final List<String> details;
    }

    @Getter
    @Builder
    public static class DatasetIntegrityReport {
        private final String overallStatus; // PASS, WARNING, ERROR
        private final int totalChecks;
        private final int passedChecks;
        private final int warningChecks;
        private final int errorChecks;
        private final int integrityScore; // 0-100
        private final LocalDateTime evaluatedAt;
        private final List<IntegrityCheckResult> checks;
    }

    @Transactional(readOnly = true)
    public DatasetIntegrityReport runIntegrityChecks() {
        List<IntegrityCheckResult> checks = new ArrayList<>();

        // 1. CAREERS CHECKS
        validateCareers(checks);

        // 2. SKILLS CHECKS
        validateSkills(checks);

        // 3. CAREER SKILL REQUIREMENTS
        validateRequirements(checks);

        // 4. PREREQUISITES & DAG CYCLES
        validatePrerequisites(checks);

        // 5. ORIENTATION PROFILES
        validateOrientationProfiles(checks);

        // 6. EDUCATION PROFILES
        validateEducationProfiles(checks);

        // 7. TRANSFERABLE ROLES
        validateTransferableRoles(checks);

        // 8. QUESTIONNAIRE
        validateQuestionnaire(checks);

        // 9. RESOURCES
        validateResources(checks);

        // Summary calculations
        int total = checks.size();
        int errors = (int) checks.stream().filter(c -> "ERROR".equals(c.getStatus())).count();
        int warnings = (int) checks.stream().filter(c -> "WARNING".equals(c.getStatus())).count();
        int passed = (int) checks.stream().filter(c -> "PASS".equals(c.getStatus())).count();

        int score = Math.max(0, 100 - (errors * 15 + warnings * 5));
        String overallStatus = errors > 0 ? "ERROR" : (warnings > 0 ? "WARNING" : "PASS");

        log.info("Dataset integrity validation completed: status={}, score={}, passed={}, warnings={}, errors={}",
                overallStatus, score, passed, warnings, errors);

        return DatasetIntegrityReport.builder()
                .overallStatus(overallStatus)
                .totalChecks(total)
                .passedChecks(passed)
                .warningChecks(warnings)
                .errorChecks(errors)
                .integrityScore(score)
                .evaluatedAt(LocalDateTime.now())
                .checks(checks)
                .build();
    }

    private void validateCareers(List<IntegrityCheckResult> checks) {
        List<Career> careers = careerRepository.findAll();
        List<String> duplicateTitles = new ArrayList<>();
        List<String> missingCategory = new ArrayList<>();
        Set<String> seenTitles = new HashSet<>();

        for (Career c : careers) {
            if (!seenTitles.add(c.getTitle().toLowerCase().trim())) {
                duplicateTitles.add("Duplicate title: '" + c.getTitle() + "' (ID: " + c.getId() + ")");
            }
            if (c.getCategory() == null || c.getCategory().isBlank()) {
                missingCategory.add("Career '" + c.getTitle() + "' has missing or empty category.");
            }
        }

        checks.add(IntegrityCheckResult.builder()
                .category("CAREERS")
                .checkName("Career Title Uniqueness")
                .status(duplicateTitles.isEmpty() ? "PASS" : "ERROR")
                .message(duplicateTitles.isEmpty() ? "All " + careers.size() + " career titles are unique." : duplicateTitles.size() + " duplicate career titles detected.")
                .details(duplicateTitles)
                .build());

        checks.add(IntegrityCheckResult.builder()
                .category("CAREERS")
                .checkName("Career Category Completeness")
                .status(missingCategory.isEmpty() ? "PASS" : "WARNING")
                .message(missingCategory.isEmpty() ? "All careers have valid categories assigned." : missingCategory.size() + " careers missing category.")
                .details(missingCategory)
                .build());
    }

    private void validateSkills(List<IntegrityCheckResult> checks) {
        List<Skill> skills = skillRepository.findAll();
        List<String> duplicateNames = new ArrayList<>();
        List<String> missingCategory = new ArrayList<>();
        List<String> orphanSkills = new ArrayList<>();
        Set<String> seenNames = new HashSet<>();

        for (Skill s : skills) {
            if (!seenNames.add(s.getName().toLowerCase().trim())) {
                duplicateNames.add("Duplicate skill name: '" + s.getName() + "' (ID: " + s.getId() + ")");
            }
            if (s.getCategory() == null && (s.getSkillCategory() == null || s.getSkillCategory().getName().isBlank())) {
                missingCategory.add("Skill '" + s.getName() + "' has no category configured.");
            }
            long reqCount = careerSkillRequirementRepository.findBySkillId(s.getId()).size();
            long qCount = questionSkillMappingRepository.findBySkillId(s.getId()).size();
            long rCount = learningResourceSkillRepository.findBySkillId(s.getId()).size();
            if (reqCount == 0 && qCount == 0 && rCount == 0) {
                orphanSkills.add("Skill '" + s.getName() + "' has 0 career requirements, 0 questions, and 0 resources.");
            }
        }

        checks.add(IntegrityCheckResult.builder()
                .category("SKILLS")
                .checkName("Skill Name Uniqueness")
                .status(duplicateNames.isEmpty() ? "PASS" : "ERROR")
                .message(duplicateNames.isEmpty() ? "All " + skills.size() + " skill names are unique." : duplicateNames.size() + " duplicate skills found.")
                .details(duplicateNames)
                .build());

        checks.add(IntegrityCheckResult.builder()
                .category("SKILLS")
                .checkName("Skill Category Assignment")
                .status(missingCategory.isEmpty() ? "PASS" : "WARNING")
                .message(missingCategory.isEmpty() ? "All skills have valid categories." : missingCategory.size() + " skills missing category.")
                .details(missingCategory)
                .build());

        checks.add(IntegrityCheckResult.builder()
                .category("SKILLS")
                .checkName("Skill Usage Coverage")
                .status(orphanSkills.isEmpty() ? "PASS" : "WARNING")
                .message(orphanSkills.isEmpty() ? "All skills are actively utilized across careers, assessments, or resources." : orphanSkills.size() + " orphan skills detected.")
                .details(orphanSkills)
                .build());
    }

    private void validateRequirements(List<IntegrityCheckResult> checks) {
        List<CareerSkillRequirement> reqs = careerSkillRequirementRepository.findAll();
        List<String> invalidLevels = new ArrayList<>();
        List<String> missingRefs = new ArrayList<>();
        List<String> duplicatePairs = new ArrayList<>();
        Set<String> seenPairs = new HashSet<>();

        for (CareerSkillRequirement r : reqs) {
            if (r.getRequiredLevel() == null || r.getRequiredLevel() < 1 || r.getRequiredLevel() > 5) {
                invalidLevels.add("Requirement ID: " + r.getId() + " has invalid level: " + r.getRequiredLevel());
            }
            if (r.getCareer() == null || r.getSkill() == null) {
                missingRefs.add("Requirement ID: " + r.getId() + " has missing Career or Skill reference.");
            } else {
                String pair = r.getCareer().getId() + ":" + r.getSkill().getId();
                if (!seenPairs.add(pair)) {
                    duplicatePairs.add("Duplicate requirement for Career '" + r.getCareer().getTitle() + "' and Skill '" + r.getSkill().getName() + "'");
                }
            }
        }

        checks.add(IntegrityCheckResult.builder()
                .category("REQUIREMENTS")
                .checkName("Requirement Level Range (1-5)")
                .status(invalidLevels.isEmpty() ? "PASS" : "ERROR")
                .message(invalidLevels.isEmpty() ? "All requirement levels are within valid 1-5 range." : invalidLevels.size() + " invalid requirement levels.")
                .details(invalidLevels)
                .build());

        checks.add(IntegrityCheckResult.builder()
                .category("REQUIREMENTS")
                .checkName("Requirement Pair Uniqueness")
                .status(duplicatePairs.isEmpty() ? "PASS" : "ERROR")
                .message(duplicatePairs.isEmpty() ? "No duplicate career-skill requirement pairs found." : duplicatePairs.size() + " duplicate pairs detected.")
                .details(duplicatePairs)
                .build());
    }

    private void validatePrerequisites(List<IntegrityCheckResult> checks) {
        List<SkillPrerequisite> prereqs = skillPrerequisiteRepository.findAll();
        List<String> cyclesOrSelfRefs = new ArrayList<>();

        Map<String, List<String>> adj = new HashMap<>();
        Map<String, String> skillNames = new HashMap<>();

        for (SkillPrerequisite p : prereqs) {
            String skillId = p.getSkill().getId();
            String prereqId = p.getPrerequisiteSkill().getId();
            skillNames.put(skillId, p.getSkill().getName());
            skillNames.put(prereqId, p.getPrerequisiteSkill().getName());

            if (skillId.equalsIgnoreCase(prereqId)) {
                cyclesOrSelfRefs.add("Self-referencing prerequisite on skill: " + p.getSkill().getName());
            }

            if (Boolean.TRUE.equals(p.getIsActive())) {
                adj.computeIfAbsent(skillId, k -> new ArrayList<>()).add(prereqId);
            }
        }

        // Standard DFS cycle detection (0: unvisited, 1: visiting, 2: visited)
        Map<String, Integer> state = new HashMap<>();
        List<String> cyclePaths = new ArrayList<>();

        for (String node : adj.keySet()) {
            if (state.getOrDefault(node, 0) == 0) {
                dfsCycleDetect(node, adj, state, new ArrayList<>(), cyclePaths, skillNames);
            }
        }

        cyclesOrSelfRefs.addAll(cyclePaths);

        boolean hasErrors = !cyclesOrSelfRefs.isEmpty();
        checks.add(IntegrityCheckResult.builder()
                .category("PREREQUISITES")
                .checkName("Skill Dependency DAG Cycle Detection")
                .status(!hasErrors ? "PASS" : "ERROR")
                .message(!hasErrors ? "Skill prerequisites form a valid Directed Acyclic Graph (DAG) with 0 cycles." : cyclesOrSelfRefs.size() + " dependency violations detected.")
                .details(cyclesOrSelfRefs)
                .build());
    }

    private void dfsCycleDetect(String u, Map<String, List<String>> adj, Map<String, Integer> state,
                                List<String> path, List<String> cycles, Map<String, String> names) {
        state.put(u, 1);
        path.add(u);

        for (String v : adj.getOrDefault(u, Collections.emptyList())) {
            int vState = state.getOrDefault(v, 0);
            if (vState == 1) {
                int idx = path.indexOf(v);
                List<String> sub = new ArrayList<>(path.subList(idx, path.size()));
                sub.add(v);
                cycles.add("Cycle detected: " + sub.stream().map(id -> names.getOrDefault(id, id)).reduce((a, b) -> a + " -> " + b).orElse(""));
            } else if (vState == 0) {
                dfsCycleDetect(v, adj, state, path, cycles, names);
            }
        }

        path.remove(path.size() - 1);
        state.put(u, 2);
    }

    private void validateOrientationProfiles(List<IntegrityCheckResult> checks) {
        List<CareerOrientationProfile> profiles = careerOrientationProfileRepository.findAll();
        List<String> invalidDimensions = new ArrayList<>();
        List<String> invalidLevels = new ArrayList<>();

        Set<String> validDims = Set.of(
                "ANALYTICAL", "SYSTEMS", "CREATIVE", "PEOPLE",
                "STRUCTURED_EXECUTION", "EXPLORATORY", "LEADERSHIP_OWNERSHIP"
        );

        for (CareerOrientationProfile p : profiles) {
            if (p.getDimension() == null || !validDims.contains(p.getDimension().toUpperCase())) {
                invalidDimensions.add("Invalid orientation dimension on profile ID: " + p.getId());
            }
            if (p.getExpectedScore() == null || p.getExpectedScore() < 0.0 || p.getExpectedScore() > 100.0) {
                invalidLevels.add("Orientation expected score out of range (0-100): " + p.getExpectedScore() + " on profile " + p.getId());
            }
        }

        List<String> orientationErrors = new ArrayList<>(invalidDimensions);
        orientationErrors.addAll(invalidLevels);

        checks.add(IntegrityCheckResult.builder()
                .category("ORIENTATION")
                .checkName("Career Orientation Dimension & Range Validity")
                .status(orientationErrors.isEmpty() ? "PASS" : "ERROR")
                .message(orientationErrors.isEmpty() ? "All " + profiles.size() + " orientation profiles are valid." : "Invalid orientation records found.")
                .details(orientationErrors)
                .build());
    }

    private void validateEducationProfiles(List<IntegrityCheckResult> checks) {
        List<CareerEducationProfile> profiles = careerEducationProfileRepository.findAll();
        List<String> invalidTiers = new ArrayList<>();

        for (CareerEducationProfile p : profiles) {
            if (p.getRelevanceTier() == null || p.getRelevanceTier().isBlank()) {
                invalidTiers.add("Missing relevance tier for career: " + p.getCareer().getTitle() + " field: " + p.getFieldOfStudy());
            }
        }

        checks.add(IntegrityCheckResult.builder()
                .category("EDUCATION")
                .checkName("Career Education Relevance Configuration")
                .status(invalidTiers.isEmpty() ? "PASS" : "WARNING")
                .message(invalidTiers.isEmpty() ? "All " + profiles.size() + " education profiles have valid relevance tiers." : invalidTiers.size() + " profiles missing relevance.")
                .details(invalidTiers)
                .build());
    }

    private void validateTransferableRoles(List<IntegrityCheckResult> checks) {
        List<CareerTransferableRole> roles = careerTransferableRoleRepository.findAll();
        List<String> invalidCoefficients = new ArrayList<>();

        for (CareerTransferableRole r : roles) {
            if (r.getRelevanceScore() == null || r.getRelevanceScore() < 0.0 || r.getRelevanceScore() > 1.0) {
                invalidCoefficients.add("Invalid transfer coefficient on role: " + r.getRoleTitle() + " -> " + r.getCareer().getTitle());
            }
        }

        checks.add(IntegrityCheckResult.builder()
                .category("TRANSFERABLE_ROLES")
                .checkName("Transferable Experience Coefficient Bounds (0.0 - 1.0)")
                .status(invalidCoefficients.isEmpty() ? "PASS" : "ERROR")
                .message(invalidCoefficients.isEmpty() ? "All " + roles.size() + " transferable role coefficients are valid." : invalidCoefficients.size() + " out of bounds coefficients.")
                .details(invalidCoefficients)
                .build());
    }

    private void validateQuestionnaire(List<IntegrityCheckResult> checks) {
        List<Question> questions = questionRepository.findAll();
        List<String> orphanOptions = new ArrayList<>();
        List<String> missingOptions = new ArrayList<>();

        for (Question q : questions) {
            if (q.getOptions() == null || q.getOptions().isEmpty()) {
                missingOptions.add("Question '" + q.getQuestion() + "' has 0 answer options.");
            }
        }

        List<QuestionOption> allOptions = questionOptionRepository.findAll();
        for (QuestionOption opt : allOptions) {
            if (opt.getQuestion() == null) {
                orphanOptions.add("Option ID " + opt.getId() + " has no parent Question reference.");
            }
        }

        checks.add(IntegrityCheckResult.builder()
                .category("QUESTIONNAIRE")
                .checkName("Assessment Options & Structure Integrity")
                .status((orphanOptions.isEmpty() && missingOptions.isEmpty()) ? "PASS" : "ERROR")
                .message((orphanOptions.isEmpty() && missingOptions.isEmpty()) ? "All " + questions.size() + " questions and " + allOptions.size() + " options are structurally intact." : "Questionnaire structural issues detected.")
                .details(orphanOptions.isEmpty() ? missingOptions : orphanOptions)
                .build());
    }

    private void validateResources(List<IntegrityCheckResult> checks) {
        List<LearningResource> resources = learningResourceRepository.findAll();
        List<String> duplicateUrls = new ArrayList<>();
        List<String> unmappedResources = new ArrayList<>();
        Set<String> seenUrls = new HashSet<>();

        for (LearningResource r : resources) {
            if (r.getUrl() != null && !seenUrls.add(r.getUrl().toLowerCase().trim())) {
                duplicateUrls.add("Duplicate URL: " + r.getUrl() + " on resource: " + r.getTitle());
            }
            if (r.getResourceSkills() == null || r.getResourceSkills().isEmpty()) {
                unmappedResources.add("Resource '" + r.getTitle() + "' is not mapped to any skill.");
            }
        }

        checks.add(IntegrityCheckResult.builder()
                .category("RESOURCES")
                .checkName("Learning Resource URL Uniqueness")
                .status(duplicateUrls.isEmpty() ? "PASS" : "WARNING")
                .message(duplicateUrls.isEmpty() ? "All " + resources.size() + " resource URLs are unique." : duplicateUrls.size() + " duplicate URLs found.")
                .details(duplicateUrls)
                .build());

        checks.add(IntegrityCheckResult.builder()
                .category("RESOURCES")
                .checkName("Learning Resource Skill Mappings")
                .status(unmappedResources.isEmpty() ? "PASS" : "WARNING")
                .message(unmappedResources.isEmpty() ? "All resources are mapped to at least one skill." : unmappedResources.size() + " resources have 0 skill mappings.")
                .details(unmappedResources)
                .build());
    }
}
