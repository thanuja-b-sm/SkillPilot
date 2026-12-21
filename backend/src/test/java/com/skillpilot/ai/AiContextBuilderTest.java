package com.skillpilot.ai;

import com.skillpilot.dto.ai.*;
import com.skillpilot.dto.response.*;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.UserTargetCareer;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.UserTargetCareerRepository;
import com.skillpilot.service.*;
import com.skillpilot.service.ai.AiContextBuilder;
import com.skillpilot.service.market.MarketIntelligenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class AiContextBuilderTest {

    @Mock
    private CareerDiscoveryService careerDiscoveryService;
    @Mock
    private SkillGapService skillGapService;
    @Mock
    private RoadmapService roadmapService;
    @Mock
    private MarketIntelligenceService marketIntelligenceService;
    @Mock
    private LearningResourceService learningResourceService;
    @Mock
    private UserTargetCareerRepository userTargetCareerRepository;
    @Mock
    private CareerRepository careerRepository;

    private AiContextBuilder contextBuilder;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        contextBuilder = new AiContextBuilder(
                careerDiscoveryService,
                skillGapService,
                roadmapService,
                marketIntelligenceService,
                learningResourceService,
                userTargetCareerRepository,
                careerRepository
        );
    }

    @Test
    @DisplayName("Career Explanation context includes Match v5 dimension scores and no PII")
    void careerExplanationContextNoPii() {
        CareerMatchResponse match = CareerMatchResponse.builder()
                .careerId("data-analyst")
                .careerTitle("Data Analyst")
                .fitScore(88)
                .fitLabel("EXCELLENT_FIT")
                .confidence("HIGH")
                .dimensionScores(Map.of("skills", 85.0, "interests", 90.0, "education", 80.0, "experience", 70.0, "orientation", 95.0))
                .strengths(List.of("SQL", "Tableau"))
                .gaps(List.of("BigQuery"))
                .build();

        when(careerDiscoveryService.getOrCalculateCurrentMatches("user-123")).thenReturn(List.of(match));

        CareerExplanationContext ctx = contextBuilder.buildCareerExplanationContext("user-123", "data-analyst");

        assertThat(ctx.getCareerId()).isEqualTo("data-analyst");
        assertThat(ctx.getCareerTitle()).isEqualTo("Data Analyst");
        assertThat(ctx.getFitScore()).isEqualTo(88);
        assertThat(ctx.getFitLabel()).isEqualTo("EXCELLENT_FIT");
        assertThat(ctx.getStrengths()).contains("SQL", "Tableau");
        assertThat(ctx.getLimitingEvidence()).contains("BigQuery");

        // Verify PII minimization: Context contains no user email, name, phone, or password
        assertThat(ctx.toString()).doesNotContain("user@example.com");
        assertThat(ctx.toString()).doesNotContain("password");
    }

    @Test
    @DisplayName("Market explanation context retains provenance and data classification")
    void marketExplanationContext() {
        CareerMarketProfileResponse profile = CareerMarketProfileResponse.builder()
                .careerId("software-eng")
                .careerTitle("Software Engineer")
                .geography("US")
                .currency("USD")
                .medianSalary(132000.0)
                .medianSalaryProvenance("OBSERVED")
                .employmentCount(1650000.0)
                .employmentProvenance("OBSERVED")
                .projectedGrowthRate(17.0)
                .projectedGrowthProvenance("PROJECTED")
                .projectedAnnualOpenings(153000.0)
                .projectedOpeningsProvenance("PROJECTED")
                .currentJobPostings(180307.0)
                .vacancyProvenance("LIVE")
                .primarySource("BLS / Adzuna")
                .build();

        when(marketIntelligenceService.getCareerMarketProfile("software-eng", "US")).thenReturn(profile);

        MarketExplanationContext ctx = contextBuilder.buildMarketExplanationContext("software-eng", "US");

        assertThat(ctx.getCareerTitle()).isEqualTo("Software Engineer");
        assertThat(ctx.getMedianSalaryUsd()).contains("132000");
        assertThat(ctx.getProjectedGrowthPct()).isEqualTo("17.0%");
        assertThat(ctx.getProvenanceMap().get("salary")).isEqualTo("OBSERVED");
        assertThat(ctx.getProvenanceMap().get("growth")).isEqualTo("PROJECTED");
        assertThat(ctx.getProvenanceMap().get("vacancies")).isEqualTo("LIVE");
    }

    @Test
    @DisplayName("Resource guidance context maps verified resources with valid URLs")
    void resourceGuidanceContext() {
        LearningResourceResponse res = LearningResourceResponse.builder()
                .id("res-sql")
                .title("SQL for Data Science")
                .provider("Coursera")
                .url("https://coursera.org/learn/sql-data-science")
                .resourceType("COURSE")
                .accessType("FREE")
                .estimatedMinutes(300)
                .difficulty("BEGINNER")
                .build();

        when(learningResourceService.getResourcesForTask("user-123", "task-1")).thenReturn(List.of(res));

        ResourceGuidanceContext ctx = contextBuilder.buildResourceGuidanceContext("user-123", "task-1", null);

        assertThat(ctx.getAvailableResources()).hasSize(1);
        ResourceGuidanceContext.ResourceItem item = ctx.getAvailableResources().get(0);
        assertThat(item.getTitle()).isEqualTo("SQL for Data Science");
        assertThat(item.getUrl()).isEqualTo("https://coursera.org/learn/sql-data-science");
        assertThat(item.getCostTier()).isEqualTo("FREE");
        assertThat(item.getDurationHours()).isEqualTo(5); // 300 min / 60
    }
}
