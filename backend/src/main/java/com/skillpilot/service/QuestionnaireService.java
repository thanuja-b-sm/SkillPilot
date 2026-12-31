package com.skillpilot.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.request.QuestionOptionRequest;
import com.skillpilot.dto.request.QuestionRequest;
import com.skillpilot.dto.response.QuestionOptionResponse;
import com.skillpilot.dto.response.QuestionResponse;
import com.skillpilot.entity.*;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QuestionnaireService {

    private final QuestionRepository questionRepository;
    private final QuestionOptionRepository questionOptionRepository;
    private final QuestionSkillMappingRepository questionSkillMappingRepository;
    private final SkillRepository skillRepository;
    private final UserRepository userRepository;
    private final QuestionnaireMapper questionnaireMapper;
    private final CompletionCalculatorService completionCalculatorService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<QuestionResponse> getActiveQuestionnaire() {
        return questionRepository.findByIsActiveTrueOrderByDisplayOrderAsc().stream()
                .map(questionnaireMapper::toQuestionResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<QuestionResponse> getAllQuestionsAdmin() {
        return getAllQuestionsAdmin(null, null);
    }

    @Transactional(readOnly = true)
    public List<QuestionResponse> getAllQuestionsAdmin(String search, Boolean active) {
        return questionRepository.findAll().stream()
                .filter(q -> active == null || active.equals(q.getIsActive()))
                .filter(q -> search == null || search.isBlank() ||
                        (q.getQuestion() != null && q.getQuestion().toLowerCase().contains(search.toLowerCase())) ||
                        (q.getSection() != null && q.getSection().toLowerCase().contains(search.toLowerCase())))
                .sorted(Comparator.comparingInt(Question::getDisplayOrder))
                .map(questionnaireMapper::toQuestionResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public QuestionResponse createQuestion(QuestionRequest req) {
        String id = (req.getId() != null && !req.getId().isBlank()) ? req.getId() : UUID.randomUUID().toString();

        Question question = Question.builder()
                .id(id)
                .section(req.getSection())
                .question(req.getQuestion())
                .description(req.getDescription())
                .type(parseQuestionType(req.getType()))
                .displayOrder(req.getDisplayOrder())
                .isActive(req.getIsActive() != null ? req.getIsActive() : true)
                .options(new ArrayList<>())
                .build();

        Question saved = questionRepository.save(question);
        return questionnaireMapper.toQuestionResponse(saved);
    }

    @Transactional
    public QuestionResponse updateQuestion(String id, QuestionRequest req) {
        Question question = questionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Question", "id", id));

        question.setSection(req.getSection());
        question.setQuestion(req.getQuestion());
        if (req.getDescription() != null) question.setDescription(req.getDescription());
        if (req.getType() != null) question.setType(parseQuestionType(req.getType()));
        if (req.getDisplayOrder() != null) question.setDisplayOrder(req.getDisplayOrder());
        if (req.getIsActive() != null) question.setIsActive(req.getIsActive());

        Question saved = questionRepository.save(question);
        return questionnaireMapper.toQuestionResponse(saved);
    }

    @Transactional
    public void deleteQuestion(String id) {
        Question question = questionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Question", "id", id));

        // Soft deactivation to preserve user answer history
        question.setIsActive(false);
        questionRepository.save(question);
    }

    @Transactional
    public QuestionOptionResponse createOption(String questionId, QuestionOptionRequest req) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResourceNotFoundException("Question", "id", questionId));

        String id = (req.getId() != null && !req.getId().isBlank()) ? req.getId() : UUID.randomUUID().toString();

        QuestionOption option = QuestionOption.builder()
                .id(id)
                .question(question)
                .optionText(req.getOptionText())
                .displayOrder(req.getDisplayOrder())
                .associatedSkills(new ArrayList<>())
                .build();

        QuestionOption saved = questionOptionRepository.save(option);
        return questionnaireMapper.toQuestionOptionResponse(saved);
    }

    @Transactional
    public QuestionOptionResponse updateOption(String id, QuestionOptionRequest req) {
        QuestionOption option = questionOptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("QuestionOption", "id", id));

        option.setOptionText(req.getOptionText());
        if (req.getDisplayOrder() != null) option.setDisplayOrder(req.getDisplayOrder());

        QuestionOption saved = questionOptionRepository.save(option);
        return questionnaireMapper.toQuestionOptionResponse(saved);
    }

    @Transactional
    public void deleteOption(String id) {
        QuestionOption option = questionOptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("QuestionOption", "id", id));
        questionOptionRepository.delete(option);
    }

    @Transactional
    public QuestionOptionResponse.SkillMappingResponse createQuestionSkillMapping(com.skillpilot.dto.request.QuestionSkillMappingRequest req) {
        QuestionOption option = questionOptionRepository.findById(req.getOptionId())
                .orElseThrow(() -> new ResourceNotFoundException("QuestionOption", "id", req.getOptionId()));
        Skill skill = skillRepository.findById(req.getSkillId())
                .orElseThrow(() -> new ResourceNotFoundException("Skill", "id", req.getSkillId()));

        if (Boolean.FALSE.equals(skill.getIsActive())) {
            throw new BadRequestException("Skill is currently inactive: " + req.getSkillId());
        }

        if (req.getWeight() < 1 || req.getWeight() > 5) {
            throw new BadRequestException("Mapping weight must be between 1 and 5");
        }

        QuestionSkillMapping mapping = questionSkillMappingRepository.findByOptionIdAndSkillId(req.getOptionId(), req.getSkillId())
                .orElseGet(() -> QuestionSkillMapping.builder()
                        .id(UUID.randomUUID().toString())
                        .option(option)
                        .skill(skill)
                        .build());

        mapping.setWeight(req.getWeight());
        QuestionSkillMapping saved = questionSkillMappingRepository.save(mapping);
        return questionnaireMapper.toSkillMappingResponse(saved);
    }

    @Transactional
    public QuestionOptionResponse.SkillMappingResponse updateQuestionSkillMapping(String id, com.skillpilot.dto.request.QuestionSkillMappingRequest req) {
        QuestionSkillMapping mapping = questionSkillMappingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("QuestionSkillMapping", "id", id));

        if (req.getWeight() != null) {
            if (req.getWeight() < 1 || req.getWeight() > 5) {
                throw new BadRequestException("Mapping weight must be between 1 and 5");
            }
            mapping.setWeight(req.getWeight());
        }

        QuestionSkillMapping saved = questionSkillMappingRepository.save(mapping);
        return questionnaireMapper.toSkillMappingResponse(saved);
    }

    @Transactional
    public void deleteQuestionSkillMapping(String id) {
        QuestionSkillMapping mapping = questionSkillMappingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("QuestionSkillMapping", "id", id));
        questionSkillMappingRepository.delete(mapping);
    }

    private QuestionType parseQuestionType(String typeStr) {
        if (typeStr == null) return QuestionType.SINGLE;
        switch (typeStr.toLowerCase()) {
            case "multiple":
                return QuestionType.MULTIPLE;
            case "scale":
                return QuestionType.SCALE;
            default:
                return QuestionType.SINGLE;
        }
    }
}
