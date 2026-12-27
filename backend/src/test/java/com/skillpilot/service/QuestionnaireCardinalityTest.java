package com.skillpilot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.request.QuestionAnswerRequest;
import com.skillpilot.entity.*;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class QuestionnaireCardinalityTest {

    private QuestionRepository questionRepository;
    private QuestionOptionRepository questionOptionRepository;
    private UserQuestionAnswerRepository userQuestionAnswerRepository;
    private UserRepository userRepository;
    private QuestionnaireService questionnaireService;

    private User user;
    private Question singleQuestion;
    private Question multipleQuestion;
    private QuestionOption opt1;
    private QuestionOption opt2;
    private QuestionOption mOpt1;
    private QuestionOption mOpt2;

    @BeforeEach
    void setUp() {
        questionRepository = mock(QuestionRepository.class);
        questionOptionRepository = mock(QuestionOptionRepository.class);
        userQuestionAnswerRepository = mock(UserQuestionAnswerRepository.class);
        userRepository = mock(UserRepository.class);

        questionnaireService = new QuestionnaireService(
                questionRepository,
                questionOptionRepository,
                mock(QuestionSkillMappingRepository.class),
                mock(SkillRepository.class),
                userQuestionAnswerRepository,
                userRepository,
                mock(QuestionnaireMapper.class),
                mock(CompletionCalculatorService.class),
                new ObjectMapper()
        );

        user = User.builder().id("u-1").email("student@test.com").build();
        singleQuestion = Question.builder().id("q-1").type(QuestionType.SINGLE).question("Pick one").isActive(true).build();
        multipleQuestion = Question.builder().id("q-2").type(QuestionType.MULTIPLE).question("Pick many").isActive(true).build();
        opt1 = QuestionOption.builder().id("opt-1-1").question(singleQuestion).optionText("A").build();
        opt2 = QuestionOption.builder().id("opt-1-2").question(singleQuestion).optionText("B").build();
        mOpt1 = QuestionOption.builder().id("opt-2-1").question(multipleQuestion).optionText("X").build();
        mOpt2 = QuestionOption.builder().id("opt-2-2").question(multipleQuestion).optionText("Y").build();

        when(userRepository.findById("u-1")).thenReturn(Optional.of(user));
        when(questionRepository.findById("q-1")).thenReturn(Optional.of(singleQuestion));
        when(questionRepository.findById("q-2")).thenReturn(Optional.of(multipleQuestion));
        when(questionOptionRepository.findById("opt-1-1")).thenReturn(Optional.of(opt1));
        when(questionOptionRepository.findById("opt-1-2")).thenReturn(Optional.of(opt2));
        when(questionOptionRepository.findById("opt-2-1")).thenReturn(Optional.of(mOpt1));
        when(questionOptionRepository.findById("opt-2-2")).thenReturn(Optional.of(mOpt2));
        when(userQuestionAnswerRepository.findByUserIdAndQuestionId(any(), any())).thenReturn(Optional.empty());
        when(userQuestionAnswerRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void rejectsMultipleOptionsForSingleChoiceQuestion() {
        QuestionAnswerRequest req = new QuestionAnswerRequest();
        QuestionAnswerRequest.AnswerItem item = new QuestionAnswerRequest.AnswerItem();
        item.setQuestionId("q-1");
        item.setSelectedOptionIds(List.of("opt-1-1", "opt-1-2"));
        req.setAnswers(List.of(item));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> questionnaireService.saveUserAnswers("u-1", req));
        assertTrue(ex.getMessage().contains("single"));
    }

    @Test
    void rejectsDuplicateOptionIds() {
        QuestionAnswerRequest req = new QuestionAnswerRequest();
        QuestionAnswerRequest.AnswerItem item = new QuestionAnswerRequest.AnswerItem();
        item.setQuestionId("q-2");
        item.setSelectedOptionIds(List.of("opt-2-1", "opt-2-1"));
        req.setAnswers(List.of(item));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> questionnaireService.saveUserAnswers("u-1", req));
        assertTrue(ex.getMessage().contains("Duplicate"));
    }

    @Test
    void acceptsValidSingleAndMultipleChoices() {
        QuestionAnswerRequest req = new QuestionAnswerRequest();
        QuestionAnswerRequest.AnswerItem i1 = new QuestionAnswerRequest.AnswerItem();
        i1.setQuestionId("q-1");
        i1.setSelectedOptionIds(List.of("opt-1-1"));
        QuestionAnswerRequest.AnswerItem i2 = new QuestionAnswerRequest.AnswerItem();
        i2.setQuestionId("q-2");
        i2.setSelectedOptionIds(List.of("opt-2-1", "opt-2-2"));
        req.setAnswers(List.of(i1, i2));

        var responses = questionnaireService.saveUserAnswers("u-1", req);
        assertEquals(2, responses.size());
    }
}
