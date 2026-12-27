package com.skillpilot.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.response.*;
import com.skillpilot.entity.*;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Authoritative service for querying the Career Evidence & Data Foundation model.
 *
 * Provides a consolidated, normalized read model across all 7 evidence dimensions:
 * 1. Career Intent (Preferences & Target Career)
 * 2. Domain Interests
 * 3. Skills (Preserving UNASSESSED / NULL vs explicit level 0)
 * 4. Education
 * 5. Experience
 * 6. Career Assessment / Work Orientation Signals (distinct from skill proficiencies)
 * 7. Work Preferences
 *
 * Also computes objective Evidence Coverage without fabricating missing evidence.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CareerEvidenceService {

    private final UserRepository userRepository;
    private final UserTargetCareerRepository userTargetCareerRepository;
    private final UserCareerInterestRepository userCareerInterestRepository;
    private final UserInterestDomainRepository userInterestDomainRepository;
    private final UserSkillRepository userSkillRepository;
    private final SkillRepository skillRepository;
    private final UserQuestionAnswerRepository userQuestionAnswerRepository;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private QuestionOptionOrientationRepository questionOptionOrientationRepository;

    public void setQuestionOptionOrientationRepository(QuestionOptionOrientationRepository repo) {
        this.questionOptionOrientationRepository = repo;
    }

    // Static mapping from question options to work orientation dimensions
    private static final Map<String, List<WorkOrientationDimension>> OPTION_ORIENTATION_MAP = new HashMap<>();

    static {
        // Q1: Analytical Problem Solving
        OPTION_ORIENTATION_MAP.put("opt-1-1", List.of(WorkOrientationDimension.ANALYTICAL));
        OPTION_ORIENTATION_MAP.put("opt-1-2", List.of(WorkOrientationDimension.PEOPLE));
        OPTION_ORIENTATION_MAP.put("opt-1-3", List.of(WorkOrientationDimension.EXPLORATORY, WorkOrientationDimension.ANALYTICAL));
        OPTION_ORIENTATION_MAP.put("opt-1-4", List.of(WorkOrientationDimension.STRUCTURED_EXECUTION));

        // Q2: Technical Building
        OPTION_ORIENTATION_MAP.put("opt-2-1", List.of(WorkOrientationDimension.SYSTEMS));
        OPTION_ORIENTATION_MAP.put("opt-2-2", List.of(WorkOrientationDimension.CREATIVE));
        OPTION_ORIENTATION_MAP.put("opt-2-3", List.of(WorkOrientationDimension.SYSTEMS, WorkOrientationDimension.ANALYTICAL));
        OPTION_ORIENTATION_MAP.put("opt-2-4", List.of(WorkOrientationDimension.SYSTEMS));

        // Q3: Data Interest
        OPTION_ORIENTATION_MAP.put("opt-3-1", List.of(WorkOrientationDimension.ANALYTICAL));
        OPTION_ORIENTATION_MAP.put("opt-3-2", List.of(WorkOrientationDimension.ANALYTICAL));
        OPTION_ORIENTATION_MAP.put("opt-3-3", List.of(WorkOrientationDimension.SYSTEMS));
        OPTION_ORIENTATION_MAP.put("opt-3-4", List.of(WorkOrientationDimension.CREATIVE));

        // Q4: Creativity & Design
        OPTION_ORIENTATION_MAP.put("opt-4-1", List.of(WorkOrientationDimension.PEOPLE, WorkOrientationDimension.CREATIVE));
        OPTION_ORIENTATION_MAP.put("opt-4-2", List.of(WorkOrientationDimension.CREATIVE));
        OPTION_ORIENTATION_MAP.put("opt-4-3", List.of(WorkOrientationDimension.EXPLORATORY));
        OPTION_ORIENTATION_MAP.put("opt-4-4", List.of(WorkOrientationDimension.SYSTEMS));

        // Q5: Systems Thinking
        OPTION_ORIENTATION_MAP.put("opt-5-1", List.of(WorkOrientationDimension.SYSTEMS));
        OPTION_ORIENTATION_MAP.put("opt-5-2", List.of(WorkOrientationDimension.SYSTEMS));
        OPTION_ORIENTATION_MAP.put("opt-5-3", List.of(WorkOrientationDimension.SYSTEMS));
        OPTION_ORIENTATION_MAP.put("opt-5-4", List.of(WorkOrientationDimension.CREATIVE));

        // Q6: Attention to Detail / Rigor
        OPTION_ORIENTATION_MAP.put("opt-6-1", List.of(WorkOrientationDimension.STRUCTURED_EXECUTION));
        OPTION_ORIENTATION_MAP.put("opt-6-2", List.of(WorkOrientationDimension.ANALYTICAL));
        OPTION_ORIENTATION_MAP.put("opt-6-3", List.of(WorkOrientationDimension.STRUCTURED_EXECUTION));
        OPTION_ORIENTATION_MAP.put("opt-6-4", List.of(WorkOrientationDimension.CREATIVE));

        // Q7: Communication & Impact
        OPTION_ORIENTATION_MAP.put("opt-7-1", List.of(WorkOrientationDimension.ANALYTICAL, WorkOrientationDimension.PEOPLE));
        OPTION_ORIENTATION_MAP.put("opt-7-2", List.of(WorkOrientationDimension.PEOPLE));
        OPTION_ORIENTATION_MAP.put("opt-7-3", List.of(WorkOrientationDimension.STRUCTURED_EXECUTION));
        OPTION_ORIENTATION_MAP.put("opt-7-4", List.of(WorkOrientationDimension.STRUCTURED_EXECUTION));

        // Q8: Collaboration & Team Dynamics
        OPTION_ORIENTATION_MAP.put("opt-8-1", List.of(WorkOrientationDimension.PEOPLE));
        OPTION_ORIENTATION_MAP.put("opt-8-2", List.of(WorkOrientationDimension.SYSTEMS));
        OPTION_ORIENTATION_MAP.put("opt-8-3", List.of(WorkOrientationDimension.SYSTEMS));
        OPTION_ORIENTATION_MAP.put("opt-8-4", List.of(WorkOrientationDimension.ANALYTICAL));

        // Q9: Experimentation & Research
        OPTION_ORIENTATION_MAP.put("opt-9-1", List.of(WorkOrientationDimension.EXPLORATORY));
        OPTION_ORIENTATION_MAP.put("opt-9-2", List.of(WorkOrientationDimension.EXPLORATORY));
        OPTION_ORIENTATION_MAP.put("opt-9-3", List.of(WorkOrientationDimension.CREATIVE, WorkOrientationDimension.EXPLORATORY));
        OPTION_ORIENTATION_MAP.put("opt-9-4", List.of(WorkOrientationDimension.SYSTEMS));

        // Q10: Structured Execution & Method
        OPTION_ORIENTATION_MAP.put("opt-10-1", List.of(WorkOrientationDimension.STRUCTURED_EXECUTION));
        OPTION_ORIENTATION_MAP.put("opt-10-2", List.of(WorkOrientationDimension.STRUCTURED_EXECUTION));
        OPTION_ORIENTATION_MAP.put("opt-10-3", List.of(WorkOrientationDimension.STRUCTURED_EXECUTION, WorkOrientationDimension.CREATIVE));
        OPTION_ORIENTATION_MAP.put("opt-10-4", List.of(WorkOrientationDimension.STRUCTURED_EXECUTION, WorkOrientationDimension.ANALYTICAL));

        // Q11: Leadership & Ownership
        OPTION_ORIENTATION_MAP.put("opt-11-1", List.of(WorkOrientationDimension.LEADERSHIP_OWNERSHIP));
        OPTION_ORIENTATION_MAP.put("opt-11-2", List.of(WorkOrientationDimension.LEADERSHIP_OWNERSHIP, WorkOrientationDimension.CREATIVE));
        OPTION_ORIENTATION_MAP.put("opt-11-3", List.of(WorkOrientationDimension.LEADERSHIP_OWNERSHIP, WorkOrientationDimension.ANALYTICAL));
        OPTION_ORIENTATION_MAP.put("opt-11-4", List.of(WorkOrientationDimension.LEADERSHIP_OWNERSHIP, WorkOrientationDimension.SYSTEMS));

        // Q12: Intellectual Curiosity / Problem Domain
        OPTION_ORIENTATION_MAP.put("opt-12-1", List.of(WorkOrientationDimension.ANALYTICAL));
        OPTION_ORIENTATION_MAP.put("opt-12-2", List.of(WorkOrientationDimension.ANALYTICAL));
        OPTION_ORIENTATION_MAP.put("opt-12-3", List.of(WorkOrientationDimension.CREATIVE, WorkOrientationDimension.PEOPLE));
        OPTION_ORIENTATION_MAP.put("opt-12-4", List.of(WorkOrientationDimension.SYSTEMS));
    }

    // Mapping of each orientation dimension to the set of question IDs that measure it
    private static final Map<WorkOrientationDimension, Set<String>> DIMENSION_RELEVANT_QUESTIONS_MAP = new EnumMap<>(WorkOrientationDimension.class);

    static {
        for (WorkOrientationDimension dim : WorkOrientationDimension.values()) {
            DIMENSION_RELEVANT_QUESTIONS_MAP.put(dim, new HashSet<>());
        }
        OPTION_ORIENTATION_MAP.forEach((optionId, dimensions) -> {
            String[] parts = optionId.split("-");
            if (parts.length >= 2) {
                String questionId = "q-" + parts[1];
                for (WorkOrientationDimension dim : dimensions) {
                    DIMENSION_RELEVANT_QUESTIONS_MAP.get(dim).add(questionId);
                }
            }
        });
    }

    @Transactional(readOnly = true)
    public CareerEvidenceSummaryResponse getEvidenceSummary(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        // 1. Target Career Evidence
        TargetCareerEvidenceDto targetCareerDto = buildTargetCareerEvidence(userId);

        // 2. Career Intent Evidence
        List<CareerIntentEvidenceDto> intentDtos = buildCareerIntentEvidence(userId);

        // 3. Domain Interests Evidence
        List<InterestEvidenceDto> interestDtos = buildInterestEvidence(userId);

        // 4. Skills Evidence (strictly preserving NULL unassessed vs 0 explicit zero)
        List<SkillEvidenceDto> skillDtos = buildSkillEvidence(userId);

        // 5. Education Evidence
        EducationEvidenceDto educationDto = buildEducationEvidence(user);

        // 6. Experience Evidence
        ExperienceEvidenceDto experienceDto = buildExperienceEvidence(user);

        // 7. Work Orientation Signals (Questionnaire Evidence separated from skills)
        List<UserQuestionAnswer> answers = userQuestionAnswerRepository.findByUserId(userId);
        List<WorkOrientationSignalDto> orientationSignals = buildWorkOrientationSignals(answers);
        long totalAnsweredQuestions = answers.stream()
                .filter(a -> a.getSelectedOptionIds() != null && !a.getSelectedOptionIds().isBlank() && !a.getSelectedOptionIds().equals("[]"))
                .count();

        // 8. Work Preferences Evidence
        WorkPreferencesEvidenceDto preferencesDto = buildWorkPreferencesEvidence(user);

        // 9. Evidence Coverage
        EvidenceCoverageDto coverageDto = computeCoverage(
                targetCareerDto != null,
                !intentDtos.isEmpty(),
                interestDtos.size(),
                skillDtos,
                educationDto,
                experienceDto,
                orientationSignals,
                (int) totalAnsweredQuestions,
                preferencesDto
        );

        return CareerEvidenceSummaryResponse.builder()
                .userId(user.getId())
                .userName(user.getName())
                .lastEvaluatedAt(LocalDateTime.now())
                .targetCareer(targetCareerDto)
                .careerIntent(intentDtos)
                .interests(interestDtos)
                .skills(skillDtos)
                .education(educationDto)
                .experience(experienceDto)
                .workOrientation(orientationSignals)
                .workPreferences(preferencesDto)
                .coverage(coverageDto)
                .build();
    }

    private TargetCareerEvidenceDto buildTargetCareerEvidence(String userId) {
        return userTargetCareerRepository.findByUserId(userId)
                .map(target -> TargetCareerEvidenceDto.builder()
                        .careerId(target.getCareer().getId())
                        .careerTitle(target.getCareer().getTitle())
                        .category(target.getCareer().getCategory())
                        .selectedAt(target.getSelectedAt())
                        .source(EvidenceSource.USER_PROVIDED.name())
                        .confidence(EvidenceConfidence.HIGH.name())
                        .build())
                .orElse(null);
    }

    private List<CareerIntentEvidenceDto> buildCareerIntentEvidence(String userId) {
        return userCareerInterestRepository.findByUserId(userId).stream()
                .map(interest -> CareerIntentEvidenceDto.builder()
                        .careerId(interest.getCareer().getId())
                        .careerTitle(interest.getCareer().getTitle())
                        .category(interest.getCareer().getCategory())
                        .preference(interest.getPreference() != null ? interest.getPreference().name() : null)
                        .source(interest.getSource() != null ? interest.getSource().name() : EvidenceSource.USER_PROVIDED.name())
                        .confidence(interest.getConfidence() != null ? interest.getConfidence().name() : EvidenceConfidence.HIGH.name())
                        .updatedAt(interest.getUpdatedAt())
                        .build())
                .sorted(Comparator.comparing(CareerIntentEvidenceDto::getCareerTitle, Comparator.nullsLast(String::compareToIgnoreCase)))
                .collect(Collectors.toList());
    }

    private List<InterestEvidenceDto> buildInterestEvidence(String userId) {
        return userInterestDomainRepository.findByUserId(userId).stream()
                .map(domain -> InterestEvidenceDto.builder()
                        .domain(domain.getDomain())
                        .source(domain.getSource() != null ? domain.getSource().name() : EvidenceSource.USER_PROVIDED.name())
                        .confidence(domain.getConfidence() != null ? domain.getConfidence().name() : EvidenceConfidence.HIGH.name())
                        .updatedAt(domain.getUpdatedAt())
                        .build())
                .sorted(Comparator.comparing(InterestEvidenceDto::getDomain, Comparator.nullsLast(String::compareToIgnoreCase)))
                .collect(Collectors.toList());
    }

    private List<SkillEvidenceDto> buildSkillEvidence(String userId) {
        List<UserSkill> userSkills = userSkillRepository.findByUserId(userId);
        Map<String, UserSkill> userSkillMap = userSkills.stream()
                .filter(us -> us.getSkill() != null)
                .collect(Collectors.toMap(us -> us.getSkill().getId(), us -> us, (a, b) -> a));

        List<Skill> activeSkills = skillRepository.findByIsActiveTrueOrderByNameAsc();

        List<SkillEvidenceDto> result = new ArrayList<>();
        for (Skill skill : activeSkills) {
            UserSkill recorded = userSkillMap.get(skill.getId());
            Integer currentLevel = null;
            String status = "UNASSESSED";
            String source = null;
            String confidence = null;
            LocalDateTime updatedAt = null;
            LocalDateTime verifiedAt = null;

            if (recorded != null) {
                currentLevel = recorded.getCurrentLevel(); // null = unassessed, 0 = explicit zero, 1..5 = assessed
                if (currentLevel != null) {
                    status = "ASSESSED";
                    source = recorded.getSource() != null ? recorded.getSource().name() : EvidenceSource.SELF_ASSESSMENT.name();
                    confidence = recorded.getConfidence() != null ? recorded.getConfidence().name() : EvidenceConfidence.MEDIUM.name();
                } else {
                    status = "UNASSESSED";
                    source = recorded.getSource() != null ? recorded.getSource().name() : EvidenceSource.SELF_ASSESSMENT.name();
                    confidence = null;
                }
                updatedAt = recorded.getUpdatedAt();
                verifiedAt = recorded.getVerifiedAt();
            }

            result.add(SkillEvidenceDto.builder()
                    .skillId(skill.getId())
                    .skillName(skill.getName())
                    .categoryId(skill.getSkillCategory() != null ? skill.getSkillCategory().getId() : null)
                    .categoryName(skill.getSkillCategory() != null ? skill.getSkillCategory().getName() : null)
                    .currentLevel(currentLevel)
                    .status(status)
                    .source(source)
                    .confidence(confidence)
                    .updatedAt(updatedAt)
                    .verifiedAt(verifiedAt)
                    .build());
        }

        // Sort: assessed first (descending level), then unassessed alphabetically
        result.sort((a, b) -> {
            boolean aAssessed = "ASSESSED".equals(a.getStatus());
            boolean bAssessed = "ASSESSED".equals(b.getStatus());
            if (aAssessed != bAssessed) {
                return Boolean.compare(bAssessed, aAssessed);
            }
            if (aAssessed) {
                int levelCompare = Integer.compare(
                        b.getCurrentLevel() != null ? b.getCurrentLevel() : -1,
                        a.getCurrentLevel() != null ? a.getCurrentLevel() : -1
                );
                if (levelCompare != 0) return levelCompare;
            }
            return String.valueOf(a.getSkillName()).compareToIgnoreCase(String.valueOf(b.getSkillName()));
        });

        return result;
    }

    private EducationEvidenceDto buildEducationEvidence(User user) {
        boolean isRecorded = (user.getDegreeLevel() != null && !user.getDegreeLevel().isBlank()) ||
                (user.getMajorFieldOfStudy() != null && !user.getMajorFieldOfStudy().isBlank()) ||
                (user.getInstitutionName() != null && !user.getInstitutionName().isBlank()) ||
                (user.getEducation() != null && !user.getEducation().isBlank());

        return EducationEvidenceDto.builder()
                .degreeLevel(user.getDegreeLevel())
                .majorFieldOfStudy(user.getMajorFieldOfStudy())
                .institutionName(user.getInstitutionName())
                .graduationYear(user.getGraduationYear())
                .educationStatus(user.getEducationStatus())
                .isRecorded(isRecorded)
                .source(isRecorded ? (user.getEducationSource() != null ? user.getEducationSource().name() : EvidenceSource.USER_PROVIDED.name()) : null)
                .confidence(isRecorded ? (user.getEducationConfidence() != null ? user.getEducationConfidence().name() : EvidenceConfidence.MEDIUM.name()) : null)
                .verifiedAt(user.getEducationVerifiedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }

    private ExperienceEvidenceDto buildExperienceEvidence(User user) {
        boolean isRecorded = (user.getCurrentJobTitle() != null && !user.getCurrentJobTitle().isBlank()) ||
                (user.getCurrentIndustry() != null && !user.getCurrentIndustry().isBlank()) ||
                (user.getExperienceYears() != null && user.getExperienceYears() > 0) ||
                (user.getEmploymentStatus() != null && !user.getEmploymentStatus().isBlank());

        return ExperienceEvidenceDto.builder()
                .currentJobTitle(user.getCurrentJobTitle())
                .currentIndustry(user.getCurrentIndustry())
                .experienceYears(user.getExperienceYears())
                .relevantExperienceYears(user.getRelevantExperienceYears())
                .employmentStatus(user.getEmploymentStatus())
                .isRecorded(isRecorded)
                .source(isRecorded ? (user.getExperienceSource() != null ? user.getExperienceSource().name() : EvidenceSource.USER_PROVIDED.name()) : null)
                .confidence(isRecorded ? (user.getExperienceConfidence() != null ? user.getExperienceConfidence().name() : EvidenceConfidence.MEDIUM.name()) : null)
                .verifiedAt(user.getExperienceVerifiedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }

    public Map<String, Double> computeOrientationScores(List<UserQuestionAnswer> answers) {
        if (answers == null || answers.isEmpty()) {
            return Collections.emptyMap();
        }
        List<WorkOrientationSignalDto> signals = buildWorkOrientationSignals(answers);
        Map<String, Double> scores = new LinkedHashMap<>();
        for (WorkOrientationSignalDto signal : signals) {
            if (signal.getScore() != null) {
                scores.put(signal.getDimension(), signal.getScore());
            }
        }
        return scores;
    }

    private List<WorkOrientationSignalDto> buildWorkOrientationSignals(List<UserQuestionAnswer> answers) {
        Map<String, List<WorkOrientationDimension>> optionMap = OPTION_ORIENTATION_MAP;
        Map<WorkOrientationDimension, Set<String>> relevantQuestionsMap = DIMENSION_RELEVANT_QUESTIONS_MAP;

        // Prefer canonical DB-backed option -> orientation mappings (V35) when available
        if (questionOptionOrientationRepository != null) {
            List<QuestionOptionOrientation> dbMappings = questionOptionOrientationRepository.findAllWithOptionAndQuestion();
            if (!dbMappings.isEmpty()) {
                Map<String, List<WorkOrientationDimension>> dynamicOptionMap = new HashMap<>();
                Map<WorkOrientationDimension, Set<String>> dynamicRelevantMap = new EnumMap<>(WorkOrientationDimension.class);
                for (WorkOrientationDimension dim : WorkOrientationDimension.values()) {
                    dynamicRelevantMap.put(dim, new HashSet<>());
                }
                for (QuestionOptionOrientation m : dbMappings) {
                    try {
                        WorkOrientationDimension dim = WorkOrientationDimension.valueOf(m.getDimension().toUpperCase(Locale.ROOT));
                        String optId = m.getOption().getId();
                        String qId = m.getOption().getQuestion().getId();
                        dynamicOptionMap.computeIfAbsent(optId, k -> new ArrayList<>()).add(dim);
                        dynamicRelevantMap.get(dim).add(qId);
                    } catch (IllegalArgumentException ex) {
                        log.warn("Ignoring unrecognized work orientation dimension [{}] on option mapping [{}]",
                                m.getDimension(), m.getId());
                    }
                }
                optionMap = dynamicOptionMap;
                relevantQuestionsMap = dynamicRelevantMap;
            }
        }

        Map<WorkOrientationDimension, Integer> dimensionSignalCounts = new EnumMap<>(WorkOrientationDimension.class);
        for (WorkOrientationDimension dim : WorkOrientationDimension.values()) {
            dimensionSignalCounts.put(dim, 0);
        }

        Set<String> answeredQuestionIds = new HashSet<>();
        for (UserQuestionAnswer answer : answers) {
            if (answer.getQuestion() != null && Boolean.FALSE.equals(answer.getQuestion().getIsActive())) {
                continue; // Inactive questions remain in history but never influence matching signals
            }
            List<String> optionIds = parseOptionIds(answer.getSelectedOptionIds());
            if (!optionIds.isEmpty()) {
                String qId = answer.getQuestion() != null ? answer.getQuestion().getId() : null;
                if (qId != null) {
                    answeredQuestionIds.add(qId);
                }
                for (String optionId : optionIds) {
                    List<WorkOrientationDimension> dimensions = optionMap.get(optionId);
                    if (dimensions != null) {
                        for (WorkOrientationDimension dim : dimensions) {
                            dimensionSignalCounts.put(dim, dimensionSignalCounts.get(dim) + 1);
                        }
                    }
                }
            }
        }

        List<WorkOrientationSignalDto> result = new ArrayList<>();
        boolean hasAnyAnswer = !answeredQuestionIds.isEmpty();

        for (WorkOrientationDimension dim : WorkOrientationDimension.values()) {
            int hits = dimensionSignalCounts.get(dim);
            Set<String> relevantQIds = relevantQuestionsMap.getOrDefault(dim, Collections.emptySet());
            int totalRelevant = (relevantQIds != null && !relevantQIds.isEmpty()) ? relevantQIds.size() : 1;
            int answeredRelevantCount = (int) answeredQuestionIds.stream().filter(relevantQIds::contains).count();

            Double score = null;
            String signalLevel;
            String source = null;
            String confidence = null;

            if (hasAnyAnswer) {
                double rawScore = Math.min(100.0, ((double) hits / (double) totalRelevant) * 100.0);
                score = BigDecimal.valueOf(rawScore).setScale(1, RoundingMode.HALF_UP).doubleValue();

                if (score >= 60.0) {
                    signalLevel = "STRONG";
                } else if (score >= 30.0) {
                    signalLevel = "MODERATE";
                } else if (score > 0.0) {
                    signalLevel = "DEVELOPING";
                } else {
                    signalLevel = "MINIMAL";
                }

                source = EvidenceSource.QUESTIONNAIRE.name();
                confidence = EvidenceConfidence.HIGH.name();
            } else {
                signalLevel = "UNASSESSED";
            }

            result.add(WorkOrientationSignalDto.builder()
                    .dimension(dim.name())
                    .title(dim.getDisplayName())
                    .description(dim.getDescription())
                    .score(score)
                    .signalLevel(signalLevel)
                    .hasEvidence(hasAnyAnswer && hits > 0)
                    .source(source)
                    .confidence(confidence)
                    .answeredQuestionsCount(answeredRelevantCount)
                    .totalRelevantQuestionsCount(totalRelevant)
                    .build());
        }

        return result;
    }

    private WorkPreferencesEvidenceDto buildWorkPreferencesEvidence(User user) {
        boolean isRecorded = (user.getPreferredWorkMode() != null && !user.getPreferredWorkMode().isBlank()) ||
                (user.getPreferredEmploymentType() != null && !user.getPreferredEmploymentType().isBlank()) ||
                user.getWeeklyHoursAvailable() != null ||
                (user.getPreferredLearningPace() != null && !user.getPreferredLearningPace().isBlank()) ||
                user.getPreferredRoadmapDuration() != null ||
                (user.getCareerGoal() != null && !user.getCareerGoal().isBlank());

        return WorkPreferencesEvidenceDto.builder()
                .preferredWorkMode(user.getPreferredWorkMode())
                .preferredEmploymentType(user.getPreferredEmploymentType())
                .weeklyHoursAvailable(user.getWeeklyHoursAvailable())
                .preferredLearningPace(user.getPreferredLearningPace())
                .preferredRoadmapDuration(user.getPreferredRoadmapDuration())
                .careerGoal(user.getCareerGoal())
                .isRecorded(isRecorded)
                .source(isRecorded ? (user.getWorkPreferencesSource() != null ? user.getWorkPreferencesSource().name() : EvidenceSource.USER_PROVIDED.name()) : null)
                .confidence(isRecorded ? (user.getWorkPreferencesConfidence() != null ? user.getWorkPreferencesConfidence().name() : EvidenceConfidence.HIGH.name()) : null)
                .build();
    }

    private EvidenceCoverageDto computeCoverage(
            boolean hasTargetCareer,
            boolean hasCareerIntents,
            int interestDomainCount,
            List<SkillEvidenceDto> skills,
            EducationEvidenceDto education,
            ExperienceEvidenceDto experience,
            List<WorkOrientationSignalDto> orientationSignals,
            int totalAnsweredQuestions,
            WorkPreferencesEvidenceDto preferences
    ) {
        Map<String, String> coverageMap = new LinkedHashMap<>();

        // 1. CAREER_INTENT
        if (hasTargetCareer) {
            coverageMap.put(EvidenceDimension.CAREER_INTENT.name(), EvidenceCoverageStatus.COMPLETE.name());
        } else if (hasCareerIntents) {
            coverageMap.put(EvidenceDimension.CAREER_INTENT.name(), EvidenceCoverageStatus.PARTIAL.name());
        } else {
            coverageMap.put(EvidenceDimension.CAREER_INTENT.name(), EvidenceCoverageStatus.NONE.name());
        }

        // 2. INTERESTS
        if (interestDomainCount >= 3) {
            coverageMap.put(EvidenceDimension.INTERESTS.name(), EvidenceCoverageStatus.COMPLETE.name());
        } else if (interestDomainCount > 0) {
            coverageMap.put(EvidenceDimension.INTERESTS.name(), EvidenceCoverageStatus.PARTIAL.name());
        } else {
            coverageMap.put(EvidenceDimension.INTERESTS.name(), EvidenceCoverageStatus.NONE.name());
        }

        // 3. SKILLS
        long assessedSkillsCount = skills.stream()
                .filter(s -> "ASSESSED".equals(s.getStatus()) && s.getCurrentLevel() != null)
                .count();
        if (assessedSkillsCount >= 10) {
            coverageMap.put(EvidenceDimension.SKILLS.name(), EvidenceCoverageStatus.COMPLETE.name());
        } else if (assessedSkillsCount > 0) {
            coverageMap.put(EvidenceDimension.SKILLS.name(), EvidenceCoverageStatus.PARTIAL.name());
        } else {
            coverageMap.put(EvidenceDimension.SKILLS.name(), EvidenceCoverageStatus.NONE.name());
        }

        // 4. EDUCATION
        if (education.getDegreeLevel() != null && education.getMajorFieldOfStudy() != null) {
            coverageMap.put(EvidenceDimension.EDUCATION.name(), EvidenceCoverageStatus.COMPLETE.name());
        } else if (education.isRecorded()) {
            coverageMap.put(EvidenceDimension.EDUCATION.name(), EvidenceCoverageStatus.PARTIAL.name());
        } else {
            coverageMap.put(EvidenceDimension.EDUCATION.name(), EvidenceCoverageStatus.NONE.name());
        }

        // 5. EXPERIENCE
        if (experience.getCurrentJobTitle() != null && experience.getExperienceYears() != null && experience.getExperienceYears() > 0) {
            coverageMap.put(EvidenceDimension.EXPERIENCE.name(), EvidenceCoverageStatus.COMPLETE.name());
        } else if (experience.isRecorded()) {
            coverageMap.put(EvidenceDimension.EXPERIENCE.name(), EvidenceCoverageStatus.PARTIAL.name());
        } else {
            coverageMap.put(EvidenceDimension.EXPERIENCE.name(), EvidenceCoverageStatus.NONE.name());
        }

        // 6. WORK_ORIENTATION
        boolean hasOrientationEvidence = orientationSignals.stream().anyMatch(WorkOrientationSignalDto::isHasEvidence);
        if (totalAnsweredQuestions >= 10) {
            coverageMap.put(EvidenceDimension.WORK_ORIENTATION.name(), EvidenceCoverageStatus.COMPLETE.name());
        } else if (hasOrientationEvidence || totalAnsweredQuestions > 0) {
            coverageMap.put(EvidenceDimension.WORK_ORIENTATION.name(), EvidenceCoverageStatus.PARTIAL.name());
        } else {
            coverageMap.put(EvidenceDimension.WORK_ORIENTATION.name(), EvidenceCoverageStatus.NONE.name());
        }

        // 7. WORK_PREFERENCES
        if (preferences.getPreferredWorkMode() != null && preferences.getWeeklyHoursAvailable() != null) {
            coverageMap.put(EvidenceDimension.WORK_PREFERENCES.name(), EvidenceCoverageStatus.COMPLETE.name());
        } else if (preferences.isRecorded()) {
            coverageMap.put(EvidenceDimension.WORK_PREFERENCES.name(), EvidenceCoverageStatus.PARTIAL.name());
        } else {
            coverageMap.put(EvidenceDimension.WORK_PREFERENCES.name(), EvidenceCoverageStatus.NONE.name());
        }

        int totalAssessed = (int) coverageMap.values().stream()
                .filter(status -> !EvidenceCoverageStatus.NONE.name().equals(status))
                .count();

        boolean isBaselineEstablished = totalAssessed >= 3;
        String summary = totalAssessed + " of " + EvidenceDimension.values().length + " evidence dimensions recorded.";

        return EvidenceCoverageDto.builder()
                .dimensionCoverage(coverageMap)
                .totalDimensionsAssessed(totalAssessed)
                .totalDimensionsCount(EvidenceDimension.values().length)
                .isBaselineEstablished(isBaselineEstablished)
                .coverageSummary(summary)
                .build();
    }

    private List<String> parseOptionIds(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            if (json.trim().startsWith("[")) {
                return objectMapper.readValue(json, new TypeReference<List<String>>() {});
            } else {
                return List.of(json.replace("\"", "").trim());
            }
        } catch (Exception e) {
            log.warn("Failed to parse selectedOptionIds JSON: {}", json);
            return Collections.emptyList();
        }
    }
}
