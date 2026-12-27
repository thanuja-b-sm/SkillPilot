package com.skillpilot.service;

import com.skillpilot.entity.*;
import com.skillpilot.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class AssessmentMappingIntegrityTest {

    @Autowired
    private QuestionRepository questionRepository;
    @Autowired
    private QuestionOptionRepository questionOptionRepository;
    @Autowired
    private QuestionOptionOrientationRepository orientationRepository;
    @Autowired
    private QuestionSkillMappingRepository skillMappingRepository;
    @Autowired
    private SkillRepository skillRepository;
    @Autowired
    private CareerEvidenceService careerEvidenceService;

    @Test
    void allActiveQuestionsAndOptionsHaveCompleteOrientationMappings() {
        List<Question> activeQuestions = questionRepository.findByIsActiveTrueOrderByDisplayOrderAsc();
        assertEquals(12, activeQuestions.size());

        List<QuestionOption> allOptions = questionOptionRepository.findAll();
        assertEquals(48, allOptions.size());

        List<QuestionOptionOrientation> orientations = orientationRepository.findAllWithOptionAndQuestion();
        assertEquals(59, orientations.size());

        Set<String> mappedOptionIds = orientations.stream()
                .map(o -> o.getOption().getId())
                .collect(Collectors.toSet());
        for (QuestionOption opt : allOptions) {
            assertTrue(mappedOptionIds.contains(opt.getId()), "Missing orientation mapping for option " + opt.getId());
        }
    }

    @Test
    void skillMappingsHaveNoOrphanedReferences() {
        Set<String> optionIds = questionOptionRepository.findAll().stream()
                .map(QuestionOption::getId).collect(Collectors.toSet());
        Set<String> skillIds = skillRepository.findAll().stream()
                .map(Skill::getId).collect(Collectors.toSet());

        List<QuestionSkillMapping> mappings = skillMappingRepository.findAll();
        assertEquals(143, mappings.size());
        for (QuestionSkillMapping m : mappings) {
            assertTrue(optionIds.contains(m.getOption().getId()), "Orphaned option in mapping " + m.getId());
            assertTrue(skillIds.contains(m.getSkill().getId()), "Orphaned skill in mapping " + m.getId());
        }
    }

    @Test
    void inactiveQuestionsDoNotInfluenceOrientationScores() {
        Question inactive = Question.builder().id("q-inactive").type(QuestionType.SINGLE).isActive(false).build();
        UserQuestionAnswer answer = UserQuestionAnswer.builder()
                .id("ans-inactive")
                .question(inactive)
                .selectedOptionIds("[\"opt-1-1\"]")
                .build();

        Map<String, Double> scores = careerEvidenceService.computeOrientationScores(List.of(answer));
        assertTrue(scores.isEmpty(), "Inactive question answers must not produce orientation scores");
    }
}
