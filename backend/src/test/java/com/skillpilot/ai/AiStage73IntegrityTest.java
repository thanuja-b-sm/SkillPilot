package com.skillpilot.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.response.LearningResourceResponse;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.UserTargetCareerRepository;
import com.skillpilot.service.LearningResourceService;
import com.skillpilot.service.RoadmapService;
import com.skillpilot.service.SkillGapService;
import com.skillpilot.service.ai.AiContextBuilder;
import com.skillpilot.service.ai.AiResponseValidator;
import com.skillpilot.service.guidance.Phase4GuidanceEvaluationService;
import com.skillpilot.service.market.MarketIntelligenceService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

class AiStage73IntegrityTest {

    private final AiResponseValidator validator = new AiResponseValidator(new ObjectMapper());

    @Test
    void validatesUrlsStrictlyWithoutSubstringBypass() {
        Set<String> allowed = Set.of("https://docs.python.org/3/tutorial/");

        assertThat(validator.isAllowedUrl("https://docs.python.org/3/tutorial/", allowed)).isTrue();
        assertThat(validator.isAllowedUrl("https://skillpilot.app/roadmap", allowed)).isTrue();
        assertThat(validator.isAllowedUrl("https://www.skillpilot.app/guidance", allowed)).isTrue();

        // Must reject deceptive lookalikes, substring tricks, unsafe schemes, private hosts
        assertThat(validator.isAllowedUrl("https://evil-skillpilot.com/phish", allowed)).isFalse();
        assertThat(validator.isAllowedUrl("https://skillpilot.app.evil.com/fake", allowed)).isFalse();
        assertThat(validator.isAllowedUrl("https://example.com/skillpilot?ref=1", allowed)).isFalse();
        assertThat(validator.isAllowedUrl("https://notlisted.example.org/course", allowed)).isFalse();
        assertThat(validator.isAllowedUrl("javascript:alert(1)", allowed)).isFalse();
        assertThat(validator.isAllowedUrl("http://127.0.0.1:8080/skillpilot", allowed)).isFalse();
        assertThat(validator.isAllowedUrl("https://user:pass@skillpilot.app/", allowed)).isFalse();
    }

    @Test
    void enforcesCompleteRfc1918BoundariesOnAllowlistedIps() {
        Set<String> allow = Set.of(
                "http://172.15.255.255/doc",
                "http://172.16.0.0/doc",
                "http://172.31.255.255/doc",
                "http://172.32.0.0/doc",
                "http://[fc00::1]/doc",
                "http://[fe80::1]/doc"
        );
        assertThat(validator.isAllowedUrl("http://172.15.255.255/doc", allow)).isTrue();
        assertThat(validator.isAllowedUrl("http://172.16.0.0/doc", allow)).isFalse();
        assertThat(validator.isAllowedUrl("http://172.31.255.255/doc", allow)).isFalse();
        assertThat(validator.isAllowedUrl("http://172.32.0.0/doc", allow)).isTrue();
        assertThat(validator.isAllowedUrl("http://[fc00::1]/doc", allow)).isFalse();
        assertThat(validator.isAllowedUrl("http://[fe80::1]/doc", allow)).isFalse();
    }

    @Test
    void rejectsMismatchedTaskAndSkillWithoutLoadingUnrelatedResources() {
        LearningResourceService lrs = Mockito.mock(LearningResourceService.class);
        UserTargetCareerRepository targetRepo = Mockito.mock(UserTargetCareerRepository.class);
        when(targetRepo.findByUserId("u-1")).thenReturn(Optional.empty());
        Mockito.doThrow(new com.skillpilot.exception.BadRequestException("Supplied skillId does not match"))
                .when(lrs).validateTaskSkillConsistency("u-1", "task-py", "sql");

        AiContextBuilder builder = new AiContextBuilder(
                Mockito.mock(Phase4GuidanceEvaluationService.class),
                Mockito.mock(SkillGapService.class),
                Mockito.mock(RoadmapService.class),
                Mockito.mock(MarketIntelligenceService.class),
                lrs,
                targetRepo,
                Mockito.mock(CareerRepository.class)
        );

        var ctx = builder.buildResourceGuidanceContext("u-1", "task-py", "sql");
        assertThat(ctx.getAvailableResources()).isEmpty();
        Mockito.verify(lrs, Mockito.never()).getResourcesForTask("u-1", "task-py");
        Mockito.verify(lrs, Mockito.never()).getResourcesForSkill("sql", "u-1");
    }

    @Test
    void rejectsAiJsonContainingDeceptiveSkillpilotUrl() {
        String raw = """
                {
                  "title": "Study Guide",
                  "summary": "Check https://evil-skillpilot.example.com/course for details.",
                  "keyPoints": ["Start today"],
                  "nextStep": "Open link"
                }
                """;
        assertThat(validator.validateAndParse(raw, "gemini", "v1", Set.of("https://docs.python.org/3/tutorial/"))).isEmpty();
    }

    @Test
    void resourceGuidanceContextLoadsSkillOnlyResourcesAndExcludesArchived() {
        LearningResourceService lrs = Mockito.mock(LearningResourceService.class);
        UserTargetCareerRepository targetRepo = Mockito.mock(UserTargetCareerRepository.class);
        when(targetRepo.findByUserId("u-1")).thenReturn(Optional.empty());
        when(lrs.getResourcesForSkill("python", "u-1")).thenReturn(List.of(
                LearningResourceResponse.builder()
                        .id("r-active").title("Python Docs").provider("PSF").url("https://docs.python.org/3/tutorial/")
                        .resourceType("TUTORIAL").accessType("FREE").difficulty("BEGINNER").estimatedMinutes(120)
                        .status("ACTIVE").verificationStatus("UNVERIFIED").sourceAuthority("OFFICIAL_DOCUMENTATION")
                        .build(),
                LearningResourceResponse.builder()
                        .id("r-arch").title("Archived").provider("Old").url("https://example.com/old")
                        .status("ARCHIVED").build()
        ));

        AiContextBuilder builder = new AiContextBuilder(
                Mockito.mock(Phase4GuidanceEvaluationService.class),
                Mockito.mock(SkillGapService.class),
                Mockito.mock(RoadmapService.class),
                Mockito.mock(MarketIntelligenceService.class),
                lrs,
                targetRepo,
                Mockito.mock(CareerRepository.class)
        );

        var ctx = builder.buildResourceGuidanceContext("u-1", null, "python");
        assertThat(ctx.getAvailableResources()).hasSize(1);
        assertThat(ctx.getAvailableResources().get(0).getResourceId()).isEqualTo("r-active");
        assertThat(ctx.getAvailableResources().get(0).getVerificationStatus()).isEqualTo("UNVERIFIED");
        assertThat(ctx.getAvailableResources().get(0).getSourceAuthority()).isEqualTo("OFFICIAL_DOCUMENTATION");
    }
}
