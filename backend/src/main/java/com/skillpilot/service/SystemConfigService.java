package com.skillpilot.service;

import com.skillpilot.dto.response.SystemHealthResponse;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.Skill;
import com.skillpilot.entity.Question;
import com.skillpilot.entity.guidance.Phase4ScoringConfiguration;
import com.skillpilot.repository.*;
import com.skillpilot.repository.guidance.Phase4ScoringConfigurationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SystemConfigService {

    private final CareerRepository careerRepository;
    private final SkillRepository skillRepository;
    private final QuestionRepository questionRepository;
    private final UserRepository userRepository;
    private final RoadmapRepository roadmapRepository;
    private final AIGenerationLogRepository aiGenerationLogRepository;
    private final Phase4ScoringConfigurationRepository phase4ScoringConfigRepository;

    private final CareerSkillRequirementRepository careerSkillRequirementRepository;
    private final QuestionSkillMappingRepository questionSkillMappingRepository;

    @Transactional(readOnly = true)
    public SystemHealthResponse getSystemHealth() {
        List<String> warnings = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        List<Career> activeCareers = careerRepository.findByIsActiveTrue();
        for (Career c : activeCareers) {
            List<com.skillpilot.entity.CareerSkillRequirement> reqs = careerSkillRequirementRepository.findByCareerId(c.getId());
            if (reqs.isEmpty()) {
                warnings.add("Active career '" + c.getTitle() + "' has 0 required skills configured.");
            } else {
                boolean hasEssential = reqs.stream().anyMatch(r -> Boolean.TRUE.equals(r.getIsEssential()));
                if (!hasEssential) {
                    warnings.add("Active career '" + c.getTitle() + "' has no essential skills marked.");
                }

                boolean hasQuestionnaireCoverage = reqs.stream().anyMatch(r ->
                        r.getSkill() != null && !questionSkillMappingRepository.findBySkillId(r.getSkill().getId()).isEmpty());
                if (!hasQuestionnaireCoverage) {
                    warnings.add("Active career '" + c.getTitle() + "' lacks questionnaire option coverage for its skills.");
                }
            }
        }

        List<Skill> activeSkills = skillRepository.findByIsActiveTrue();
        for (Skill s : activeSkills) {
            if (careerSkillRequirementRepository.findBySkillId(s.getId()).isEmpty()) {
                warnings.add("Active skill '" + s.getName() + "' is not assigned to any career requirement.");
            }
            if (questionSkillMappingRepository.findBySkillId(s.getId()).isEmpty()) {
                warnings.add("Active skill '" + s.getName() + "' has no questionnaire option mappings.");
            }
        }

        List<Question> questions = questionRepository.findAll();
        for (Question q : questions) {
            if (q.getOptions() == null || q.getOptions().isEmpty()) {
                errors.add("Question '" + q.getQuestion() + "' has no configured answer options.");
            } else {
                boolean hasAnySkillMapping = q.getOptions().stream()
                        .anyMatch(opt -> opt.getAssociatedSkills() != null && !opt.getAssociatedSkills().isEmpty());
                if (!hasAnySkillMapping) {
                    warnings.add("Question '" + q.getQuestion() + "' has no options with skill mappings.");
                }
            }
        }

        int healthScore = Math.max(0, 100 - (errors.size() * 10 + warnings.size() * 3));
        String status = errors.isEmpty() ? (warnings.isEmpty() ? "HEALTHY" : "WARNING") : "ERROR";

        return SystemHealthResponse.builder()
                .status(status)
                .healthScore(healthScore)
                .activeCareersCount(activeCareers.size())
                .activeSkillsCount(activeSkills.size())
                .totalRequirementsCount((int) careerSkillRequirementRepository.count())
                .totalQuestionnaireMappingsCount((int) questionSkillMappingRepository.count())
                .totalQuestionsCount(questions.size())
                .warnings(warnings)
                .errors(errors)
                .build();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDashboardStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("activeCareers", careerRepository.countByIsActiveTrue());
        stats.put("activeSkills", skillRepository.countByIsActiveTrue());
        stats.put("activeQuestions", questionRepository.countByIsActiveTrue());
        stats.put("careerSkillRequirementCount", careerSkillRequirementRepository.count());
        stats.put("questionSkillMappingCount", questionSkillMappingRepository.count());
        stats.put("totalUsers", userRepository.count());
        stats.put("totalRoadmaps", roadmapRepository.count());
        stats.put("totalAiLogs", aiGenerationLogRepository.count());
        Phase4ScoringConfiguration activePhase4 = phase4ScoringConfigRepository.findFirstByIsActiveTrue().orElse(null);
        String activeMethod = activePhase4 != null
                ? activePhase4.getSuitabilityVersion() + " / " + activePhase4.getReadinessVersion()
                : "Unavailable";
        String activeCfg = activePhase4 != null
                ? activePhase4.getConfigVersion()
                : "Unavailable";
        stats.put("scoringVersion", activeMethod);
        stats.put("algorithmVersion", activeMethod);
        stats.put("matchingConfigVersion", activeCfg);
        return stats;
    }
}
