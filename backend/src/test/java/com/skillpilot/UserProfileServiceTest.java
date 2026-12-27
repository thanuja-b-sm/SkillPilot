package com.skillpilot;

import com.skillpilot.dto.request.ProfileUpdateRequest;
import com.skillpilot.dto.response.UserProfileResponse;
import com.skillpilot.entity.User;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.service.CompletionCalculatorService;
import com.skillpilot.service.UserProfileMapper;
import com.skillpilot.service.UserProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class UserProfileServiceTest {

    private UserRepository userRepository;
    private UserProfileMapper userProfileMapper;
    private CompletionCalculatorService completionCalculatorService;
    private UserProfileService userProfileService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        completionCalculatorService = new CompletionCalculatorService();
        userProfileMapper = new UserProfileMapper(completionCalculatorService);
        userProfileService = new UserProfileService(userRepository, userProfileMapper, completionCalculatorService);
    }

    @Test
    void updatesCoreProfileFieldsSuccessfully() {
        User user = User.builder()
                .id("u1")
                .name("Old Name")
                .email("test@skillpilot.io")
                .build();

        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProfileUpdateRequest request = ProfileUpdateRequest.builder()
                .name("Alex Chen")
                .title("Aspiring Cloud Architect")
                .location("Seattle, WA")
                .country("United States")
                .degreeLevel("Bachelor's Degree")
                .institutionName("University of Washington")
                .majorFieldOfStudy("Information Systems")
                .graduationYear(2025)
                .educationStatus("Enrolled / In Progress")
                .employmentStatus("Student / Learning")
                .experienceYears(1)
                .careerInterests("Cloud & Infrastructure, Software Engineering")
                .careerGoal("Target Cloud Architecture Role")
                .preferredWorkMode("Remote")
                .preferredEmploymentType("Full-Time")
                .build();

        UserProfileResponse response = userProfileService.updateUserProfile("u1", request);

        assertThat(response).isNotNull();
        assertThat(response.getName()).isEqualTo("Alex Chen");
        assertThat(response.getTitle()).isEqualTo("Aspiring Cloud Architect");
        assertThat(response.getLocation()).isEqualTo("Seattle, WA");
        assertThat(response.getCountry()).isEqualTo("United States");
        assertThat(response.getDegreeLevel()).isEqualTo("Bachelor's Degree");
        assertThat(response.getMajorFieldOfStudy()).isEqualTo("Information Systems");
        assertThat(response.getCareerInterests()).isEqualTo("Cloud & Infrastructure, Software Engineering");
        assertThat(response.getCompletionPercentage()).isGreaterThan(0);
    }
}
