package com.skillpilot;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.request.CareerInterestSelectionRequest;
import com.skillpilot.dto.request.UserInterestsUpdateRequest;
import com.skillpilot.dto.response.UserInterestsResponse;
import com.skillpilot.entity.*;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.UserCareerInterestRepository;
import com.skillpilot.repository.UserInterestDomainRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.security.JwtTokenProvider;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.UserInterestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class UserInterestReconciliationTest {

    @Autowired
    private UserInterestService userInterestService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CareerRepository careerRepository;

    @Autowired
    private UserInterestDomainRepository domainRepository;

    @Autowired
    private UserCareerInterestRepository careerInterestRepository;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final String TEST_USER_ID = "user-reconcile-test-001";
    private String jwtToken;

    @BeforeEach
    void setUp() {
        // Clean up any existing state for test user
        careerInterestRepository.deleteAll(careerInterestRepository.findByUserId(TEST_USER_ID));
        domainRepository.deleteAll(domainRepository.findByUserId(TEST_USER_ID));

        User user = userRepository.findById(TEST_USER_ID).orElseGet(() -> {
            User newUser = User.builder()
                    .id(TEST_USER_ID)
                    .email("reconcile-test@example.com")
                    .name("Reconciliation Test User")
                    .passwordHash(passwordEncoder.encode("Password123!"))
                    .role(UserRole.STUDENT)
                    .isVerified(true)
                    .completionPercentage(0)
                    .build();
            return userRepository.save(newUser);
        });

        SecurityUser securityUser = new SecurityUser(user);
        org.springframework.security.authentication.UsernamePasswordAuthenticationToken auth =
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        securityUser, null, securityUser.getAuthorities());
        jwtToken = jwtTokenProvider.generateToken(auth);
    }

    @Test
    @DisplayName("Test 1: First save - [\"AI & Machine Learning\", \"Data & Analytics\"] -> 2 rows")
    void test1_firstSaveDomains() {
        UserInterestsUpdateRequest request = UserInterestsUpdateRequest.builder()
                .domains(List.of("AI & Machine Learning", "Data & Analytics"))
                .build();

        UserInterestsResponse response = userInterestService.updateUserInterests(TEST_USER_ID, request);

        assertThat(response.getDomains()).containsExactlyInAnyOrder("AI & Machine Learning", "Data & Analytics");

        List<UserInterestDomain> saved = domainRepository.findByUserId(TEST_USER_ID);
        assertThat(saved).hasSize(2);
        assertThat(saved.stream().map(UserInterestDomain::getDomain))
                .containsExactlyInAnyOrder("AI & Machine Learning", "Data & Analytics");
    }

    @Test
    @DisplayName("Test 2: Same payload again -> success, still exactly 2 rows")
    void test2_saveSamePayloadAgain() {
        UserInterestsUpdateRequest request = UserInterestsUpdateRequest.builder()
                .domains(List.of("AI & Machine Learning", "Data & Analytics"))
                .build();

        userInterestService.updateUserInterests(TEST_USER_ID, request);
        List<UserInterestDomain> firstSave = domainRepository.findByUserId(TEST_USER_ID);
        assertThat(firstSave).hasSize(2);
        Set<String> firstIds = firstSave.stream().map(UserInterestDomain::getId).collect(Collectors.toSet());

        // Execute same request again
        UserInterestsResponse secondResponse = userInterestService.updateUserInterests(TEST_USER_ID, request);
        assertThat(secondResponse.getDomains()).containsExactlyInAnyOrder("AI & Machine Learning", "Data & Analytics");

        List<UserInterestDomain> secondSave = domainRepository.findByUserId(TEST_USER_ID);
        assertThat(secondSave).hasSize(2);
        Set<String> secondIds = secondSave.stream().map(UserInterestDomain::getId).collect(Collectors.toSet());

        // Entities were reused (no unnecessary drops/recreates)
        assertThat(secondIds).isEqualTo(firstIds);
    }

    @Test
    @DisplayName("Test 3: Input contains duplicates -> success, exactly 2 rows")
    void test3_inputContainsDuplicates() {
        UserInterestsUpdateRequest request = UserInterestsUpdateRequest.builder()
                .domains(List.of(
                        "AI & Machine Learning",
                        "AI & Machine Learning",
                        "Data & Analytics"
                ))
                .build();

        UserInterestsResponse response = userInterestService.updateUserInterests(TEST_USER_ID, request);
        assertThat(response.getDomains()).containsExactlyInAnyOrder("AI & Machine Learning", "Data & Analytics");

        List<UserInterestDomain> saved = domainRepository.findByUserId(TEST_USER_ID);
        assertThat(saved).hasSize(2);
    }

    @Test
    @DisplayName("Test 4: Replace [\"AI & Machine Learning\", \"Data & Analytics\"] with [\"Software Engineering\"] -> exactly 1 row")
    void test4_replaceDomains() {
        // First save
        userInterestService.updateUserInterests(TEST_USER_ID, UserInterestsUpdateRequest.builder()
                .domains(List.of("AI & Machine Learning", "Data & Analytics"))
                .build());
        assertThat(domainRepository.findByUserId(TEST_USER_ID)).hasSize(2);

        // Replace
        UserInterestsResponse response = userInterestService.updateUserInterests(TEST_USER_ID, UserInterestsUpdateRequest.builder()
                .domains(List.of("Software Engineering"))
                .build());

        assertThat(response.getDomains()).containsExactly("Software Engineering");

        List<UserInterestDomain> saved = domainRepository.findByUserId(TEST_USER_ID);
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getDomain()).isEqualTo("Software Engineering");
    }

    @Test
    @DisplayName("Test 5: Partial replacement -> [\"AI & Machine Learning\"] -> exactly 1 row")
    void test5_partialReplacement() {
        userInterestService.updateUserInterests(TEST_USER_ID, UserInterestsUpdateRequest.builder()
                .domains(List.of("AI & Machine Learning", "Data & Analytics"))
                .build());

        UserInterestsResponse response = userInterestService.updateUserInterests(TEST_USER_ID, UserInterestsUpdateRequest.builder()
                .domains(List.of("AI & Machine Learning"))
                .build());

        assertThat(response.getDomains()).containsExactly("AI & Machine Learning");

        List<UserInterestDomain> saved = domainRepository.findByUserId(TEST_USER_ID);
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getDomain()).isEqualTo("AI & Machine Learning");
    }

    @Test
    @DisplayName("Test 6: Career preference first save -> success")
    void test6_careerPreferenceFirstSave() {
        UserInterestsUpdateRequest request = UserInterestsUpdateRequest.builder()
                .careerInterests(List.of(
                        CareerInterestSelectionRequest.builder()
                                .careerId("machine-learning-engineer")
                                .preference("INTERESTED")
                                .build()
                ))
                .build();

        UserInterestsResponse response = userInterestService.updateUserInterests(TEST_USER_ID, request);
        assertThat(response.getCareerInterests()).hasSize(1);
        assertThat(response.getCareerInterests().get(0).getCareerId()).isEqualTo("machine-learning-engineer");
        assertThat(response.getCareerInterests().get(0).getPreference()).isEqualTo("INTERESTED");

        List<UserCareerInterest> saved = careerInterestRepository.findByUserId(TEST_USER_ID);
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getCareer().getId()).isEqualTo("machine-learning-engineer");
        assertThat(saved.get(0).getPreference()).isEqualTo(CareerPreference.INTERESTED);
    }

    @Test
    @DisplayName("Test 7: Same career preference again -> success, exactly one row")
    void test7_sameCareerPreferenceAgain() {
        UserInterestsUpdateRequest request = UserInterestsUpdateRequest.builder()
                .careerInterests(List.of(
                        CareerInterestSelectionRequest.builder()
                                .careerId("machine-learning-engineer")
                                .preference("INTERESTED")
                                .build()
                ))
                .build();

        userInterestService.updateUserInterests(TEST_USER_ID, request);
        List<UserCareerInterest> first = careerInterestRepository.findByUserId(TEST_USER_ID);
        assertThat(first).hasSize(1);
        String firstId = first.get(0).getId();

        // Save same again
        UserInterestsResponse response = userInterestService.updateUserInterests(TEST_USER_ID, request);
        assertThat(response.getCareerInterests()).hasSize(1);

        List<UserCareerInterest> second = careerInterestRepository.findByUserId(TEST_USER_ID);
        assertThat(second).hasSize(1);
        assertThat(second.get(0).getId()).isEqualTo(firstId);
        assertThat(second.get(0).getPreference()).isEqualTo(CareerPreference.INTERESTED);
    }

    @Test
    @DisplayName("Test 8: Change INTERESTED -> MAYBE -> same DB row updated")
    void test8_changePreferenceToMaybe() {
        userInterestService.updateUserInterests(TEST_USER_ID, UserInterestsUpdateRequest.builder()
                .careerInterests(List.of(
                        CareerInterestSelectionRequest.builder()
                                .careerId("machine-learning-engineer")
                                .preference("INTERESTED")
                                .build()
                ))
                .build());

        List<UserCareerInterest> initial = careerInterestRepository.findByUserId(TEST_USER_ID);
        assertThat(initial).hasSize(1);
        String initialId = initial.get(0).getId();
        assertThat(initial.get(0).getPreference()).isEqualTo(CareerPreference.INTERESTED);

        // Update to MAYBE
        UserInterestsResponse response = userInterestService.updateUserInterests(TEST_USER_ID, UserInterestsUpdateRequest.builder()
                .careerInterests(List.of(
                        CareerInterestSelectionRequest.builder()
                                .careerId("machine-learning-engineer")
                                .preference("MAYBE")
                                .build()
                ))
                .build());

        assertThat(response.getCareerInterests().get(0).getPreference()).isEqualTo("MAYBE");

        List<UserCareerInterest> updated = careerInterestRepository.findByUserId(TEST_USER_ID);
        assertThat(updated).hasSize(1);
        assertThat(updated.get(0).getId()).isEqualTo(initialId); // Same row ID
        assertThat(updated.get(0).getPreference()).isEqualTo(CareerPreference.MAYBE);
    }

    @Test
    @DisplayName("Test 9: Send exact same complete payload twice -> two HTTP 2xx responses, no duplicates")
    void test9_sendExactSameCompletePayloadTwiceHttp() throws Exception {
        UserInterestsUpdateRequest payload = UserInterestsUpdateRequest.builder()
                .domains(List.of("AI & Machine Learning", "Data & Analytics"))
                .careerInterests(List.of(
                        CareerInterestSelectionRequest.builder()
                                .careerId("machine-learning-engineer")
                                .preference("INTERESTED")
                                .build(),
                        CareerInterestSelectionRequest.builder()
                                .careerId("data-scientist")
                                .preference("MAYBE")
                                .build()
                ))
                .build();

        String json = objectMapper.writeValueAsString(payload);

        // First HTTP PUT request
        mockMvc.perform(put("/api/user/interests")
                        .header("Authorization", "Bearer " + jwtToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());

        // Second identical HTTP PUT request
        mockMvc.perform(put("/api/user/interests")
                        .header("Authorization", "Bearer " + jwtToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());

        // Verify database state: no duplicates
        List<UserInterestDomain> domains = domainRepository.findByUserId(TEST_USER_ID);
        assertThat(domains).hasSize(2);
        assertThat(domains.stream().map(UserInterestDomain::getDomain))
                .containsExactlyInAnyOrder("AI & Machine Learning", "Data & Analytics");

        List<UserCareerInterest> careers = careerInterestRepository.findByUserId(TEST_USER_ID);
        assertThat(careers).hasSize(2);
        assertThat(careers.stream().map(c -> c.getCareer().getId()))
                .containsExactlyInAnyOrder("machine-learning-engineer", "data-scientist");
    }

    @Test
    @DisplayName("Test 10: Rapid duplicate frontend submission -> one effective persisted state, no 500")
    void test10_rapidDuplicateFrontendSubmission() throws Exception {
        UserInterestsUpdateRequest payload = UserInterestsUpdateRequest.builder()
                .domains(List.of("AI & Machine Learning", "Data & Analytics"))
                .careerInterests(List.of(
                        CareerInterestSelectionRequest.builder()
                                .careerId("machine-learning-engineer")
                                .preference("INTERESTED")
                                .build(),
                        CareerInterestSelectionRequest.builder()
                                .careerId("data-scientist")
                                .preference("MAYBE")
                                .build()
                ))
                .build();

        int threadCount = 4;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<UserInterestsResponse>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            futures.add(executor.submit(() -> {
                startLatch.await();
                return userInterestService.updateUserInterests(TEST_USER_ID, payload);
            }));
        }

        // Release all threads simultaneously
        startLatch.countDown();

        for (Future<UserInterestsResponse> future : futures) {
            UserInterestsResponse res = future.get(10, TimeUnit.SECONDS);
            assertThat(res).isNotNull();
            assertThat(res.getDomains()).containsExactlyInAnyOrder("AI & Machine Learning", "Data & Analytics");
        }

        executor.shutdown();

        // Exactly one effective state, zero duplicate entries in DB
        List<UserInterestDomain> domains = domainRepository.findByUserId(TEST_USER_ID);
        assertThat(domains).hasSize(2);

        List<UserCareerInterest> careers = careerInterestRepository.findByUserId(TEST_USER_ID);
        assertThat(careers).hasSize(2);
    }
}
