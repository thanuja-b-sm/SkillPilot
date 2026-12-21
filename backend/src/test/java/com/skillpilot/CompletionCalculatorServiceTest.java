package com.skillpilot;

import com.skillpilot.entity.Skill;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserSkill;
import com.skillpilot.service.CompletionCalculatorService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CompletionCalculatorServiceTest {

    private CompletionCalculatorService calculatorService;

    @BeforeEach
    void setUp() {
        calculatorService = new CompletionCalculatorService();
    }

    @Test
    void nullUserReturnsZero() {
        assertThat(calculatorService.calculateCompletionPercentage(null)).isEqualTo(0);
    }

    @Test
    void emptyUserReturnsZero() {
        User user = User.builder().name(null).build();
        assertThat(calculatorService.calculateCompletionPercentage(user)).isEqualTo(0);
    }

    @Test
    void fullyPopulatedUserReturnsOneHundred() {
        User user = User.builder()
                .name("Jane Doe")
                .title("Software Engineer")
                .location("San Francisco")
                .country("USA")
                .degreeLevel("Bachelor's Degree")
                .institutionName("MIT")
                .majorFieldOfStudy("Computer Science")
                .employmentStatus("Employed Full-Time")
                .currentJobTitle("Junior Developer")
                .experienceYears(2)
                .careerInterests("Software Engineering, Cloud")
                .careerGoal("Become Senior Backend Architect")
                .preferredWorkMode("Remote")
                .skills(List.of(
                        UserSkill.builder().skill(Skill.builder().id("s1").build()).level(3).build(),
                        UserSkill.builder().skill(Skill.builder().id("s2").build()).level(4).build(),
                        UserSkill.builder().skill(Skill.builder().id("s3").build()).level(2).build(),
                        UserSkill.builder().skill(Skill.builder().id("s4").build()).level(5).build(),
                        UserSkill.builder().skill(Skill.builder().id("s5").build()).level(3).build()
                ))
                .build();

        int score = calculatorService.calculateCompletionPercentage(user);
        assertThat(score).isEqualTo(100);
    }
}
