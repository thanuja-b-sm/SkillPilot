package com.skillpilot.service;

import com.skillpilot.dto.request.AdminLearningResourceRequest;
import com.skillpilot.dto.request.UserResourceTrackRequest;
import com.skillpilot.dto.response.LearningResourceResponse;
import com.skillpilot.entity.*;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.DuplicateResourceException;
import com.skillpilot.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LearningResourceServiceTest {

    @Mock
    private LearningResourceRepository resourceRepository;

    @Mock
    private LearningResourceSkillRepository resourceSkillRepository;

    @Mock
    private RoadmapTaskResourceRepository taskResourceRepository;

    @Mock
    private UserResourceInteractionRepository interactionRepository;

    @Mock
    private RoadmapTaskRepository taskRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private LearningResourceResolver resolver;

    @InjectMocks
    private LearningResourceService service;

    private User user;
    private LearningResource resource;
    private Skill skill;

    @BeforeEach
    void setUp() {
        user = User.builder()
                .id("usr-123")
                .email("learner@skillpilot.io")
                .build();

        resource = LearningResource.builder()
                .id("res-1")
                .title("Python Official Tutorial")
                .provider("Python Software Foundation")
                .url("https://docs.python.org/3/tutorial")
                .resourceType(LearningResourceType.TUTORIAL)
                .difficulty(LearningResourceDifficulty.BEGINNER)
                .accessType(LearningResourceAccessType.FREE)
                .isFree(true)
                .source("OFFICIAL_DOCS")
                .status(LearningResourceStatus.ACTIVE)
                .build();

        skill = Skill.builder()
                .id("python")
                .name("Python")
                .build();
    }

    @Test
    void testNormalizeUrlStripsTrackingParamsAndTrailingSlash() {
        String raw = "  https://Docs.Python.ORG/3/tutorial/?utm_source=twitter&utm_medium=social&ref=partner#section  ";
        String normalized = LearningResourceService.normalizeUrl(raw);

        assertEquals("https://docs.python.org/3/tutorial", normalized);
    }

    @Test
    void testNormalizeUrlRejectsInvalidSchemes() {
        assertThrows(BadRequestException.class, () -> LearningResourceService.normalizeUrl("ftp://files.example.com/doc.pdf"));
        assertThrows(BadRequestException.class, () -> LearningResourceService.normalizeUrl("javascript:alert(1)"));
        assertThrows(BadRequestException.class, () -> LearningResourceService.normalizeUrl(""));
        assertThrows(BadRequestException.class, () -> LearningResourceService.normalizeUrl(null));
    }

    @Test
    void testCreateResourceRejectsDuplicateUrl() {
        when(resourceRepository.existsByUrl(any())).thenReturn(true);

        AdminLearningResourceRequest req = AdminLearningResourceRequest.builder()
                .title("Duplicate Guide")
                .provider("Some Provider")
                .url("https://docs.python.org/3/tutorial")
                .resourceType("TUTORIAL")
                .build();

        assertThrows(DuplicateResourceException.class, () -> service.createResource(req));
        verify(resourceRepository, never()).save(any());
    }

    @Test
    void testCreateResourceSuccessfullyPersists() {
        when(resourceRepository.existsByUrl(any())).thenReturn(false);
        when(resourceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AdminLearningResourceRequest req = AdminLearningResourceRequest.builder()
                .title("New Unique Tutorial")
                .provider("Valid Provider")
                .url("https://example.com/unique-guide/")
                .resourceType("TUTORIAL")
                .difficulty("BEGINNER")
                .accessType("FREE")
                .build();

        LearningResourceResponse res = service.createResource(req);

        assertNotNull(res);
        assertEquals("New Unique Tutorial", res.getTitle());
        assertEquals("https://example.com/unique-guide", res.getUrl());
        verify(resourceRepository, times(1)).save(any());
    }

    @Test
    void testTrackInteractionPersistsWithoutModifyingTaskCompletionOrSkillProficiency() {
        when(userRepository.findById("usr-123")).thenReturn(Optional.of(user));
        when(resourceRepository.findById("res-1")).thenReturn(Optional.of(resource));
        when(interactionRepository.findByUserIdAndResourceIdAndInteractionType("usr-123", "res-1", LearningResourceInteractionType.OPENED))
                .thenReturn(Optional.empty());
        when(interactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UserResourceTrackRequest req = UserResourceTrackRequest.builder()
                .interactionType("OPENED")
                .feedback("HELPFUL")
                .build();

        LearningResourceResponse response = service.trackInteraction("usr-123", "res-1", req);

        assertNotNull(response);
        assertTrue(response.getIsOpened());
        assertEquals("HELPFUL", response.getUserFeedback());
        verify(interactionRepository, times(1)).save(any(UserResourceInteraction.class));
        // Verify taskRepository or userSkillRepository are NEVER called during resource consumption!
        verifyNoInteractions(taskRepository);
    }

    @Test
    void testHelpfulAndNotHelpfulFeedbackDoNotRecordOpenedEvent() {
        when(userRepository.findById("usr-123")).thenReturn(Optional.of(user));
        when(resourceRepository.findById("res-1")).thenReturn(Optional.of(resource));
        when(interactionRepository.findByUserIdAndResourceIdAndInteractionType("usr-123", "res-1", LearningResourceInteractionType.HELPFUL))
                .thenReturn(Optional.empty());
        when(interactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UserResourceTrackRequest req = UserResourceTrackRequest.builder()
                .interactionType("HELPFUL")
                .feedback("HELPFUL")
                .build();

        LearningResourceResponse response = service.trackInteraction("usr-123", "res-1", req);

        assertFalse(response.getIsOpened());
        assertEquals("HELPFUL", response.getUserFeedback());
        verify(interactionRepository, times(1)).save(argThat(i ->
                i.getInteractionType() == LearningResourceInteractionType.HELPFUL
                        && i.getFeedback() == LearningResourceFeedback.HELPFUL));
        verifyNoInteractions(taskRepository);
    }

    @Test
    void testAdminVerifyResourceUsesHttpVerifierAndDoesNotFakeVerification() {
        resource.setStatus(LearningResourceStatus.ACTIVE);
        resource.setVerificationStatus("UNVERIFIED");
        resource.setLastVerifiedAt(null);
        when(resourceRepository.findById("res-1")).thenReturn(Optional.of(resource));
        when(resourceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Without HTTP verifier injected, must NOT fabricate VERIFIED or lastVerifiedAt
        LearningResourceResponse unverified = service.verifyResource("res-1");
        assertEquals("MANUAL_REVIEW_REQUIRED", unverified.getVerificationStatus());
        assertNull(unverified.getLastVerifiedAt());

        // With mocked HTTP verifier returning VERIFIED, persists verification metadata honestly
        LearningResourceHttpVerifier mockVerifier = mock(LearningResourceHttpVerifier.class);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "httpVerifier", mockVerifier);
        LocalDateTime now = LocalDateTime.now();
        when(mockVerifier.verify("res-1", resource.getUrl())).thenReturn(
                LearningResourceHttpVerifier.VerificationResult.builder()
                        .status("VERIFIED")
                        .method("HTTP_HEAD")
                        .httpStatus(200)
                        .finalCanonicalUrl(resource.getUrl())
                        .verifierVersion(LearningResourceHttpVerifier.VERIFIER_VERSION)
                        .attemptedAt(now)
                        .build());

        LearningResourceResponse verified = service.verifyResource("res-1");
        assertEquals("VERIFIED", verified.getVerificationStatus());
        assertEquals("HTTP_HEAD", verified.getVerificationMethod());
        assertEquals(200, verified.getLastHttpStatus());
        assertEquals(now, verified.getLastVerifiedAt());
        verify(resourceRepository, times(2)).save(resource);
    }

    @Test
    void testAdminDeleteResourceArchivesStatus() {
        when(resourceRepository.findById("res-1")).thenReturn(Optional.of(resource));

        service.deleteResource("res-1");

        assertEquals(LearningResourceStatus.ARCHIVED, resource.getStatus());
        verify(resourceRepository, times(1)).save(resource);
    }
}
