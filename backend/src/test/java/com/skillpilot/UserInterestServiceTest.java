package com.skillpilot;

import com.skillpilot.dto.request.CareerInterestSelectionRequest;
import com.skillpilot.dto.request.UserInterestsUpdateRequest;
import com.skillpilot.dto.response.UserInterestsResponse;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.CareerPreference;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserCareerInterest;
import com.skillpilot.entity.UserInterestDomain;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.UserCareerInterestRepository;
import com.skillpilot.repository.UserInterestDomainRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.service.CompletionCalculatorService;
import com.skillpilot.service.UserInterestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class UserInterestServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CareerRepository careerRepository;

    @Mock
    private UserInterestDomainRepository domainRepository;

    @Mock
    private UserCareerInterestRepository careerInterestRepository;

    @Mock
    private CompletionCalculatorService completionCalculatorService;

    @InjectMocks
    private UserInterestService userInterestService;

    private User testUser;
    private Career testCareer;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id("user-123")
                .name("Alex Learner")
                .email("alex@example.com")
                .build();

        testCareer = Career.builder()
                .id("career-ai")
                .title("AI Engineer")
                .category("Artificial Intelligence")
                .isActive(true)
                .build();
    }

    @Test
    void testGetUserInterests() {
        when(userRepository.existsById("user-123")).thenReturn(true);
        when(domainRepository.findByUserId("user-123")).thenReturn(List.of(
                UserInterestDomain.builder().domain("Artificial Intelligence").build(),
                UserInterestDomain.builder().domain("Software Engineering").build()
        ));
        when(careerInterestRepository.findByUserId("user-123")).thenReturn(List.of(
                UserCareerInterest.builder()
                        .career(testCareer)
                        .preference(CareerPreference.INTERESTED)
                        .build()
        ));

        UserInterestsResponse response = userInterestService.getUserInterests("user-123");

        assertNotNull(response);
        assertEquals(2, response.getDomains().size());
        assertTrue(response.getDomains().contains("Artificial Intelligence"));
        assertEquals(1, response.getCareerInterests().size());
        assertEquals("INTERESTED", response.getCareerInterests().get(0).getPreference());
    }

    @Test
    void testUpdateUserInterests() {
        when(userRepository.findByIdWithLock("user-123")).thenReturn(Optional.of(testUser));
        when(careerRepository.findByIsActiveTrue()).thenReturn(List.of(testCareer));
        when(domainRepository.findByUserId("user-123")).thenReturn(List.of());
        when(careerInterestRepository.findByUserId("user-123")).thenReturn(List.of());
        when(careerRepository.findAllById(any())).thenReturn(List.of(testCareer));

        when(userRepository.existsById("user-123")).thenReturn(true);

        UserInterestsUpdateRequest request = UserInterestsUpdateRequest.builder()
                .domains(List.of("Artificial Intelligence"))
                .careerInterests(List.of(
                        CareerInterestSelectionRequest.builder()
                                .careerId("career-ai")
                                .preference("INTERESTED")
                                .build()
                ))
                .build();

        UserInterestsResponse response = userInterestService.updateUserInterests("user-123", request);

        assertNotNull(response);
        verify(domainRepository).saveAll(any());
        verify(domainRepository).flush();
        verify(careerInterestRepository).saveAll(any());
        verify(careerInterestRepository).flush();
    }
}
