package com.skillpilot.service.market;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.response.CareerMarketProfileResponse;
import com.skillpilot.dto.response.DatasetImportPreviewResponse;
import com.skillpilot.dto.response.MarketSourceHealthResponse;
import com.skillpilot.entity.*;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.repository.*;
import com.skillpilot.service.AdminAuditService;
import com.skillpilot.service.matching.CareerMatchingEngineV5;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MarketProviderIntegrationTest {

    private ObjectMapper objectMapper;
    private OnetIngestionAdapter onetAdapter;
    private BlsMarketAdapter blsAdapter;
    private SriLankaDcsMarketAdapter dcsAdapter;
    private MarketSourceHealthService healthService;
    private CareerIngestionPipelineService pipelineService;
    private MarketIntelligenceService intelligenceService;

    private MarketSourceMetadataRepository metadataRepository;
    private MarketObservationRepository observationRepository;
    private MarketSkillDemandRepository skillDemandRepository;
    private CareerExternalMappingRepository mappingRepository;
    private CareerAliasRepository aliasRepository;
    private CareerRepository careerRepository;
    private DataIngestionRunRepository runRepository;
    private StagedCareerRecordRepository stagedRecordRepository;
    private AdminAuditService auditService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        onetAdapter = new OnetIngestionAdapter();
        blsAdapter = new BlsMarketAdapter();
        dcsAdapter = new SriLankaDcsMarketAdapter();

        metadataRepository = mock(MarketSourceMetadataRepository.class);
        observationRepository = mock(MarketObservationRepository.class);
        skillDemandRepository = mock(MarketSkillDemandRepository.class);
        mappingRepository = mock(CareerExternalMappingRepository.class);
        aliasRepository = mock(CareerAliasRepository.class);
        careerRepository = mock(CareerRepository.class);
        runRepository = mock(DataIngestionRunRepository.class);
        stagedRecordRepository = mock(StagedCareerRecordRepository.class);
        auditService = mock(AdminAuditService.class);

        healthService = new MarketSourceHealthService(
                metadataRepository, runRepository, stagedRecordRepository,
                mappingRepository, observationRepository, onetAdapter, blsAdapter, dcsAdapter
        );
        pipelineService = new CareerIngestionPipelineService(
                onetAdapter, blsAdapter, dcsAdapter, runRepository, stagedRecordRepository,
                careerRepository, mappingRepository, aliasRepository,
                observationRepository, healthService, auditService, objectMapper
        );
        intelligenceService = new MarketIntelligenceService(
                observationRepository, skillDemandRepository, metadataRepository,
                mappingRepository, careerRepository
        );
    }

    @Test
    @DisplayName("O*NET configuration reflects API key presence truthfully")
    void onetConfigurationTruthfulness() {
        ReflectionTestUtils.setField(onetAdapter, "onetApiKey", "placeholder-key");
        assertThat(onetAdapter.isConfigured()).isTrue();

        ReflectionTestUtils.setField(onetAdapter, "onetApiKey", "");
        assertThat(onetAdapter.isConfigured()).isFalse();
    }

    @Test
    @DisplayName("O*NET official TSV release parser validates, deduplicates, and labels fixtures")
    void onetTsvParsingAndValidation() {
        String tsv = "O*NET-SOC Code\tTitle\tDescription\tCategory\tJob Zone\tAlternate Titles\tSkills\n"
                + "15-1252.00\tSoftware Developers\tDesign and build software applications.\tEngineering\t4\tSoftware Engineer;App Dev\tPython:4:true;SQL:3:true\n"
                + "15-1252.00\tDuplicate Role\tDuplicate SOC should be rejected.\tEngineering\t4\t\t\n"
                + "BAD-CODE\tInvalid Role\tBad SOC format.\tEngineering\t4\t\t\n";

        var preview = onetAdapter.validateAndPreview(
                new ByteArrayInputStream(tsv.getBytes(StandardCharsets.UTF_8)), "31.1", true);

        assertThat(preview.getProvider()).isEqualTo("ONET");
        assertThat(preview.getDetectedFormat()).isEqualTo("ONET_TSV");
        assertThat(preview.getDataClassification()).isEqualTo("DEVELOPMENT_FIXTURE");
        assertThat(preview.isDevelopmentFixture()).isTrue();
        assertThat(preview.getTotalRows()).isEqualTo(3);
        assertThat(preview.getValidRows()).isEqualTo(1);
        assertThat(preview.getDuplicateCount()).isEqualTo(1);
        assertThat(preview.getRejectedCount()).isEqualTo(2);
        assertThat(preview.isValid()).isFalse();
    }

    @Test
    @DisplayName("O*NET preview is strictly read-only and detects NEW/UPDATED/UNCHANGED")
    void onetPreviewIsReadOnlyAndDetectsDeltas() {
        Career existing = Career.builder().id("software-engineer").title("Software Developers").description("Old description").build();
        when(mappingRepository.findBySource("ONET")).thenReturn(List.of(
                CareerExternalMapping.builder().source("ONET").externalId("15-1252.00").career(existing).build()
        ));
        when(careerRepository.findAll()).thenReturn(List.of(existing));
        when(aliasRepository.findAll()).thenReturn(List.of());

        String csv = "soc_code,title,description,category,job_zone\n"
                + "15-1252.00,Software Developers,Updated description from release.,Engineering,4\n"
                + "15-2051.00,Data Scientists,Analyze structured and unstructured data.,Data,5\n";

        DatasetImportPreviewResponse preview = pipelineService.previewDatasetImport(
                "ONET", csv.getBytes(StandardCharsets.UTF_8), "31.1", false);

        assertThat(preview.isValid()).isTrue();
        assertThat(preview.getNewCount()).isEqualTo(1);
        assertThat(preview.getUpdatedCount()).isEqualTo(1);
        assertThat(preview.getUnchangedCount()).isEqualTo(0);
        assertThat(preview.getPayloadSha256()).hasSize(64);
        verifyNoInteractions(runRepository, stagedRecordRepository, auditService);
    }

    @Test
    @DisplayName("DCS parser enforces LK-only geography and valid date periods")
    void dcsParserEnforcesSriLankaProvenance() {
        String csv = "career_id,slsco_code,metric_type,value,unit,currency,geography,period_start,period_end,sample_size,coverage,methodology,confidence\n"
                + "software-engineer,2512,MEDIAN_SALARY,280000,CURRENCY_MONTHLY,LKR,LK,2026-01-01,2026-06-30,1200,NATIONAL,DCS_LABOUR_FORCE_SURVEY,MEDIUM\n"
                + "software-engineer,2512,MEDIAN_SALARY,130000,CURRENCY_ANNUAL,USD,US,2026-01-01,2026-06-30,500,NATIONAL,FOREIGN_SOURCE,MEDIUM\n"
                + "software-engineer,2512,EMPLOYMENT_COUNT,38000,PERSONS,,LK,2026-06-30,2026-01-01,500,NATIONAL,DCS_LABOUR_FORCE_SURVEY,MEDIUM\n";

        var preview = dcsAdapter.validateAndPreview(
                new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), "LFS-2026-Q2", true);

        assertThat(preview.getProvider()).isEqualTo("DCS");
        assertThat(preview.getValidRows()).isEqualTo(1);
        assertThat(preview.getRejectedCount()).isEqualTo(2);
        assertThat(preview.isValid()).isFalse();
        assertThat(preview.getErrors()).anyMatch(e -> e.getField().equals("geography"));
        assertThat(preview.getErrors()).anyMatch(e -> e.getField().equals("period_end"));
    }

    @Test
    @DisplayName("Retired providers cannot be previewed, staged, or health-tested as active")
    void retiredProvidersAreBlocked() {
        for (String retired : List.of("ESCO", "ADZUNA", "ILOSTAT")) {
            assertThat(healthService.isRetiredSource(retired)).isTrue();
            assertThat(healthService.isActiveSource(retired)).isFalse();
            assertThat(healthService.isSourceConfigured(retired)).isFalse();

            assertThatThrownBy(() -> pipelineService.previewDatasetImport(retired, "a,b\n1,2\n".getBytes(StandardCharsets.UTF_8), "1.0", true))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("retired");

            MarketSourceMetadata meta = MarketSourceMetadata.builder().source(retired).displayName(retired).status("HEALTHY").build();
            when(metadataRepository.findBySource(retired)).thenReturn(Optional.of(meta));
            MarketSourceHealthResponse health = healthService.testSourceConnection(retired);
            assertThat(health.getStatus()).isEqualTo("RETIRED");
            assertThat(health.getIsConfigured()).isFalse();
        }
    }

    @Test
    @DisplayName("DCS is deferred for Phase 1 and honestly rejects active imports")
    void dcsConnectionTestIsTruthful() {
        assertThat(healthService.isDeferredSource("DCS")).isTrue();
        assertThat(healthService.isActiveSource("DCS")).isFalse();

        assertThatThrownBy(() -> pipelineService.previewDatasetImport("DCS", "a,b\n1,2\n".getBytes(StandardCharsets.UTF_8), "1.0", true))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("deferred");

        MarketSourceMetadata meta = MarketSourceMetadata.builder().source("DCS").displayName("DCS").status("DATASET_NOT_IMPORTED").build();
        when(metadataRepository.findBySource("DCS")).thenReturn(Optional.of(meta));

        MarketSourceHealthResponse health = healthService.testSourceConnection("DCS");
        assertThat(health.getStatus()).isEqualTo("DEFERRED");
        assertThat(health.getLastError()).contains("deferred");
    }

    @Test
    @DisplayName("BLS is active with US-only release-file import model")
    void blsConnectionTestIsTruthful() {
        assertThat(healthService.isActiveSource("BLS")).isTrue();
        assertThat(healthService.isRetiredSource("BLS")).isFalse();

        MarketSourceMetadata meta = MarketSourceMetadata.builder().source("BLS").displayName("BLS").status("DATASET_NOT_IMPORTED").build();
        when(metadataRepository.findBySource("BLS")).thenReturn(Optional.of(meta));

        MarketSourceHealthResponse health = healthService.testSourceConnection("BLS");
        assertThat(health.getStatus()).isEqualTo("DATASET_NOT_IMPORTED");
        assertThat(health.getLastError()).contains("US geography only");
    }

    @Test
    @DisplayName("O*NET connection test reports NOT_CONFIGURED without API key")
    void onetConnectionTestWithoutKey() {
        ReflectionTestUtils.setField(healthService, "onetApiKey", "");
        MarketSourceMetadata meta = MarketSourceMetadata.builder().source("ONET").displayName("O*NET").status("HEALTHY").build();
        when(metadataRepository.findBySource("ONET")).thenReturn(Optional.of(meta));

        MarketSourceHealthResponse health = healthService.testSourceConnection("ONET");
        assertThat(health.getStatus()).isEqualTo("NOT_CONFIGURED");
    }

    @Test
    @DisplayName("Scheduler only queries active providers (ONET and BLS)")
    void schedulerOnlyChecksActiveSources() {
        when(metadataRepository.findAll()).thenReturn(List.of(
                MarketSourceMetadata.builder().source("ONET").status("NOT_CONFIGURED").build(),
                MarketSourceMetadata.builder().source("BLS").status("DATASET_NOT_IMPORTED").build(),
                MarketSourceMetadata.builder().source("DCS").status("DEFERRED").build(),
                MarketSourceMetadata.builder().source("ESCO").status("RETIRED").build()
        ));

        MarketSourceScheduler scheduler = new MarketSourceScheduler(healthService);
        scheduler.runScheduledSourceHealthCheck();
        assertThat(healthService.getActiveSourceHealth()).extracting(MarketSourceHealthResponse::getSource)
                .containsExactlyInAnyOrder("ONET", "BLS");
    }

    @Test
    @DisplayName("Synthetic fixtures are quarantined and never produce fabricated employers or demand")
    void syntheticFixturesAreQuarantined() {
        Career career = Career.builder().id("software-engineer").title("Software Engineer").build();
        when(careerRepository.findById("software-engineer")).thenReturn(Optional.of(career));

        MarketObservation fixtureObs = MarketObservation.builder()
                .career(career).source("BLS").metricType("MEDIAN_SALARY").numericValue(130160.0)
                .currency("USD").unit("CURRENCY_ANNUAL").geography("US")
                .dataClassification("DEVELOPMENT_FIXTURE").isSyntheticFixture(true)
                .confidence("INSUFFICIENT_DATA")
                .retrievedAt(LocalDateTime.now()).build();
        when(observationRepository.findByCareerIdAndGeographyOrderByRetrievedAtDesc("software-engineer", "US"))
                .thenReturn(List.of(fixtureObs));

        CareerMarketProfileResponse profile = intelligenceService.getCareerMarketProfile("software-engineer", "US");
        assertThat(profile.getAvailability()).isFalse();
        assertThat(profile.getDataClassification()).isEqualTo("DEVELOPMENT_FIXTURE");
        assertThat(profile.getDemandLevel()).isEqualTo("INSUFFICIENT_DATA");
        assertThat(profile.getConfidence()).isEqualTo("INSUFFICIENT_DATA");
        assertThat(profile.getTopEmployers()).isEmpty();
        assertThat(profile.getMedianSalary()).isNull();
    }

    @Test
    @DisplayName("Historical market observations preserve provenance and LK never shows foreign vacancies")
    void historicalProvenancePreservedAndLkStrict() {
        Career career = Career.builder().id("software-engineer").title("Software Engineer").build();
        when(careerRepository.findById("software-engineer")).thenReturn(Optional.of(career));

        MarketObservation dcsObs = MarketObservation.builder()
                .career(career).source("DCS").metricType("MEDIAN_SALARY").numericValue(280000.0)
                .currency("LKR").unit("CURRENCY_MONTHLY").geography("LK")
                .periodStart(LocalDate.of(2026, 1, 1)).periodEnd(LocalDate.of(2026, 6, 30))
                .retrievedAt(LocalDateTime.now()).build();
        when(observationRepository.findByCareerIdAndGeographyOrderByRetrievedAtDesc("software-engineer", "LK"))
                .thenReturn(List.of(dcsObs));
        when(metadataRepository.findBySource("DCS")).thenReturn(Optional.of(
                MarketSourceMetadata.builder().source("DCS").displayName("Sri Lanka Department of Census and Statistics").currentRelease("LFS 2026 Q2").build()
        ));

        CareerMarketProfileResponse lk = intelligenceService.getCareerMarketProfile("software-engineer", "LK");
        assertThat(lk.getGeography()).isEqualTo("LK");
        assertThat(lk.getCurrency()).isEqualTo("LKR");
        assertThat(lk.getCurrentJobPostings()).isNull();
        assertThat(lk.getPrimarySource()).contains("Department of Census and Statistics");

        // Career Matching Engine v5 remains independent of market services
        assertThat(CareerMatchingEngineV5.class.getDeclaredFields()).noneMatch(
                f -> f.getType().getSimpleName().contains("Market")
        );
    }

    @Test
    @DisplayName("Staging O*NET fixture creates run and staged records without marking official provider IMPORTED")
    void stagingOnetFixtureDoesNotMarkOfficialImported() {
        when(runRepository.save(any(DataIngestionRun.class))).thenAnswer(i -> i.getArgument(0));
        when(stagedRecordRepository.saveAll(any())).thenAnswer(i -> i.getArgument(0));
        when(mappingRepository.findBySource("ONET")).thenReturn(List.of());
        when(careerRepository.findAll()).thenReturn(List.of());
        when(aliasRepository.findAll()).thenReturn(List.of());

        String csv = "soc_code,title,description,category,job_zone\n"
                + "15-1252.00,Software Developers,Develop software systems.,Engineering,4\n";

        DataIngestionRun run = pipelineService.stageDatasetImport(
                "ONET", csv.getBytes(StandardCharsets.UTF_8), "31.1", true, "admin-1", "admin@test", "127.0.0.1");

        assertThat(run.getStatus()).isEqualTo("COMPLETED");
        assertThat(run.getSourceVersion()).contains("DEVELOPMENT_FIXTURE");
        assertThat(run.getNewCount()).isEqualTo(1);
        verify(stagedRecordRepository, times(1)).saveAll(any());
        verify(metadataRepository, never()).save(any());
    }
}
