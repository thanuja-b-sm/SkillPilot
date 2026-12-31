package com.skillpilot;

import com.skillpilot.entity.User;
import com.skillpilot.service.CompletionCalculatorService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CompletionCalculatorServiceTest {

    private final CompletionCalculatorService calculator = new CompletionCalculatorService();

    @Test
    void emptyUserReturnsZero() {
        assertThat(calculator.calculateCompletionPercentage(new User())).isEqualTo(0);
        assertThat(calculator.calculateCompletionPercentage(null)).isEqualTo(0);
    }

    @Test
    void completeProfileFieldsReturn100WithoutSkillDependency() {
        User u = User.builder()
                .name("Alex")
                .title("CS Student")
                .location("Colombo")
                .country("Sri Lanka")
                .degreeLevel("Bachelor's")
                .institutionName("University of Colombo")
                .majorFieldOfStudy("Computer Science")
                .employmentStatus("Student")
                .currentJobTitle("Intern")
                .experienceYears(1)
                .careerInterests("AI")
                .careerGoal("AI Engineer")
                .preferredWorkMode("Remote")
                .build();
        assertThat(calculator.calculateCompletionPercentage(u)).isEqualTo(100);
    }
}
