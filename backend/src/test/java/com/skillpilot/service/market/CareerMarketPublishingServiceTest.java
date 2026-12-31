package com.skillpilot.service.market;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.request.PublishStagedCareersRequest;
import com.skillpilot.entity.*;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.repository.*;
import com.skillpilot.service.AdminAuditService;
import com.skillpilot.service.DatasetIntegrityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CareerMarketPublishingServiceTest {

    @Mock private StagedCareerRecordRepository stagedRecordRepository;
    @Mock private CareerRepository careerRepository;
    @Mock private CareerExternalMappingRepository externalMappingRepository;
    @Mock private CareerAliasRepository aliasRepository;
    @Mock private CareerDatasetVersionRepository datasetVersionRepository;
    @Mock private SkillRepository skillRepository;
    @Mock private CareerSkillRequirementRepository requirementRepository;
    @Mock private com.skillpilot.repository.okb.CareerRiasecProfileRepository careerRiasecProfileRepository;
    @Mock private AdminAuditService auditService;
    @Mock private DatasetIntegrityService integrityService;

    private CareerMarketPublishingService publishingService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        publishingService = new CareerMarketPublishingService(
                stagedRecordRepository,
                careerRepository,
                externalMappingRepository,
                aliasRepository,
                datasetVersionRepository,
                skillRepository,
                requirementRepository,
                careerRiasecProfileRepository,
                auditService,
                integrityService,
                objectMapper
        );
    }

    private void stubCommonPublishSuccess() {
        when(careerRepository.save(any(Career.class))).thenAnswer(inv -> inv.getArgument(0));
        when(careerRepository.countByIsActiveTrue()).thenReturn(13L);
        when(datasetVersionRepository.findFirstByStatusOrderByPublishedAtDesc("ACTIVE")).thenReturn(Optional.empty());
        when(integrityService.runIntegrityChecks()).thenReturn(
                DatasetIntegrityService.DatasetIntegrityReport.builder()
                        .overallStatus("HEALTHY")
                        .integrityScore(100)
                        .build()
        );
    }

    private DataIngestionRun runWithVersion(String id, String version) {
        return DataIngestionRun.builder()
                .id(id)
                .source("ONET")
                .sourceVersion(version)
                .status("COMPLETED")
                .build();
    }

    private StagedCareerRecord approvedRecord(String externalId, String careerId, String title,
                                              String category, String description, String confidence,
                                              String skillsJson, DataIngestionRun run) {
        return StagedCareerRecord.builder()
                .id(UUID.randomUUID().toString())
                .ingestionRun(run)
                .source("ONET")
                .sourceExternalId(externalId)
                .sourceTitle(title)
                .proposedCareerId(careerId)
                .proposedTitle(title)
                .proposedCategory(category)
                .proposedDescription(description)
                .changeType("NEW")
                .reviewStatus("APPROVED")
                .mappingStatus("HIGH_CONFIDENCE")
                .confidence(confidence)
                .stagedSkillsJson(skillsJson)
                .reviewedBy("admin@skillpilot.io")
                .reviewedAt(LocalDateTime.of(2026, 12, 27, 10, 0))
                .build();
    }

    private Skill skill(String id, String name) {
        return Skill.builder()
                .id(id)
                .name(name)
                .category(SkillCategory.builder().id("cat-tech").name("Technical").build())
                .isActive(true)
                .build();
    }

    @Test
    @DisplayName("P4-D1: Preserves MEDIUM confidence, sourceVersion, VERIFIED status, and mappingRationale")
    void preservesMediumConfidenceAndProvenance() {
        DataIngestionRun run = runWithVersion("run-onet-311", "31.1");
        StagedCareerRecord rec = approvedRecord(
                "15-1252.00", "career-new-dev", "New Developer Role",
                "Software", "Builds reliable systems.", "MEDIUM", "[]", run
        );
        when(stagedRecordRepository.findByReviewStatus("APPROVED")).thenReturn(List.of(rec));
        when(careerRepository.findById("career-new-dev")).thenReturn(Optional.empty());
        when(careerRepository.findByTitle("New Developer Role")).thenReturn(Optional.empty());
        when(externalMappingRepository.findByCareerIdAndSourceAndExternalId("career-new-dev", "ONET", "15-1252.00"))
                .thenReturn(Optional.empty());
        stubCommonPublishSuccess();

        Map<String, Object> result = publishingService.publishApprovedRecords(
                PublishStagedCareersRequest.builder().versionName("golden-2026.12").build(),
                "admin-1", "admin@skillpilot.io", "127.0.0.1"
        );

        ArgumentCaptor<CareerExternalMapping> mappingCaptor = ArgumentCaptor.forClass(CareerExternalMapping.class);
        verify(externalMappingRepository).save(mappingCaptor.capture());
        CareerExternalMapping saved = mappingCaptor.getValue();

        assertThat(saved.getMappingConfidence()).isEqualTo("MEDIUM");
        assertThat(saved.getSourceVersion()).isEqualTo("31.1");
        assertThat(saved.getReviewStatus()).isEqualTo("VERIFIED");
        assertThat(saved.getMappingRationale())
                .contains("mappingStatus=HIGH_CONFIDENCE")
                .contains("runId=run-onet-311")
                .contains("reviewedBy=admin@skillpilot.io");
        assertThat(result.get("createdMappings")).isEqualTo(1);
    }

    @Test
    @DisplayName("P4-D1: Preserves PENDING_REVIEW when staged mapping is ambiguous (LOW_CONFIDENCE)")
    void keepsPendingReviewForAmbiguousMapping() {
        DataIngestionRun run = runWithVersion("run-onet-311", "31.1");
        StagedCareerRecord rec = approvedRecord(
                "15-2051.00", "career-ambig", "Ambiguous Role",
                "Data", "Analyzes data.", "LOW", "[]", run
        );
        rec.setMappingStatus("LOW_CONFIDENCE");
        when(stagedRecordRepository.findByReviewStatus("APPROVED")).thenReturn(List.of(rec));
        when(careerRepository.findById("career-ambig")).thenReturn(Optional.empty());
        when(careerRepository.findByTitle("Ambiguous Role")).thenReturn(Optional.empty());
        when(externalMappingRepository.findByCareerIdAndSourceAndExternalId("career-ambig", "ONET", "15-2051.00"))
                .thenReturn(Optional.empty());
        stubCommonPublishSuccess();

        publishingService.publishApprovedRecords(
                PublishStagedCareersRequest.builder().build(), "admin-1", "admin@skillpilot.io", "127.0.0.1"
        );

        ArgumentCaptor<CareerExternalMapping> captor = ArgumentCaptor.forClass(CareerExternalMapping.class);
        verify(externalMappingRepository).save(captor.capture());
        assertThat(captor.getValue().getMappingConfidence()).isEqualTo("LOW");
        assertThat(captor.getValue().getReviewStatus()).isEqualTo("PENDING_REVIEW");
    }

    @Test
    @DisplayName("P4-D1: Preserves curated existing mapping status and never downgrades or overwrites it")
    void preservesCuratedExistingMapping() {
        DataIngestionRun run = runWithVersion("run-onet-311", "31.1");
        Career existingCareer = Career.builder()
                .id("software-engineer").title("Software Engineer")
                .category("Software").description("Existing description.")
                .demoScope("PRIMARY_DEMO").isActive(true).build();
        CareerExternalMapping curatedMapping = CareerExternalMapping.builder()
                .id("map-1").career(existingCareer).source("ONET").externalId("15-1252.00")
                .sourceVersion("31.1").mappingConfidence("HIGH")
                .reviewStatus("VERIFIED_AGAINST_31_1").build();
        StagedCareerRecord rec = approvedRecord(
                "15-1252.00", "software-engineer", "Software Engineer",
                "Software", "Updated description.", "MEDIUM", "[]", run
        );

        when(stagedRecordRepository.findByReviewStatus("APPROVED")).thenReturn(List.of(rec));
        when(careerRepository.findById("software-engineer")).thenReturn(Optional.of(existingCareer));
        when(externalMappingRepository.findByCareerIdAndSourceAndExternalId("software-engineer", "ONET", "15-1252.00"))
                .thenReturn(Optional.of(curatedMapping));
        stubCommonPublishSuccess();

        Map<String, Object> result = publishingService.publishApprovedRecords(
                PublishStagedCareersRequest.builder().build(), "admin-1", "admin@skillpilot.io", "127.0.0.1"
        );

        verify(externalMappingRepository, never()).save(any(CareerExternalMapping.class));
        assertThat(curatedMapping.getReviewStatus()).isEqualTo("VERIFIED_AGAINST_31_1");
        assertThat(curatedMapping.getMappingConfidence()).isEqualTo("HIGH");
        assertThat(result.get("preservedMappings")).isEqualTo(1);
    }

    @Test
    @DisplayName("P4-D1: Rejects missing confidence instead of fabricating HIGH")
    void rejectsMissingConfidence() {
        DataIngestionRun run = runWithVersion("run-onet-311", "31.1");
        StagedCareerRecord rec = approvedRecord(
                "15-1252.00", "career-x", "Role X", "Software", "Desc.", "  ", "[]", run
        );
        when(stagedRecordRepository.findByReviewStatus("APPROVED")).thenReturn(List.of(rec));
        when(careerRepository.findById("career-x")).thenReturn(Optional.empty());
        when(careerRepository.findByTitle("Role X")).thenReturn(Optional.empty());
        when(careerRepository.save(any(Career.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> publishingService.publishApprovedRecords(
                PublishStagedCareersRequest.builder().build(), "admin-1", "admin@skillpilot.io", "127.0.0.1"
        )).isInstanceOf(BadRequestException.class)
                .hasMessageContaining("confidence is missing");
    }

    @Test
    @DisplayName("P4-D2: Publishes valid staged_skills_json into career_skill_requirements without duplicates")
    void publishesValidStagedSkillsIdempotently() {
        DataIngestionRun run = runWithVersion("run-onet-311", "31.1");
        String skillsJson = """
                [
                  {"externalSkillId":"ONET-PYTHON","skillName":"Python","requiredLevel":4,"isEssential":true},
                  {"externalSkillId":"ONET-PYTHON-DUP","skillName":"python","requiredLevel":2,"isEssential":false},
                  {"externalSkillId":"ONET-SQL","skillName":"SQL","requiredLevel":3,"isEssential":false}
                ]
                """;
        StagedCareerRecord rec = approvedRecord(
                "15-2051.00", "career-data", "Data Specialist",
                "Data", "Works with data.", "HIGH", skillsJson, run
        );
        Skill python = skill("skill-python", "Python");
        Skill sql = skill("skill-sql", "SQL");

        when(stagedRecordRepository.findByReviewStatus("APPROVED")).thenReturn(List.of(rec));
        when(careerRepository.findById("career-data")).thenReturn(Optional.empty());
        when(careerRepository.findByTitle("Data Specialist")).thenReturn(Optional.empty());
        when(externalMappingRepository.findByCareerIdAndSourceAndExternalId("career-data", "ONET", "15-2051.00"))
                .thenReturn(Optional.empty());
        when(skillRepository.findByNameIgnoreCase("Python")).thenReturn(Optional.of(python));
        when(skillRepository.findByNameIgnoreCase("python")).thenReturn(Optional.of(python));
        when(skillRepository.findByNameIgnoreCase("SQL")).thenReturn(Optional.of(sql));
        when(requirementRepository.findByCareerIdAndSkillId("career-data", "skill-python")).thenReturn(Optional.empty());
        when(requirementRepository.findByCareerIdAndSkillId("career-data", "skill-sql")).thenReturn(Optional.empty());
        stubCommonPublishSuccess();

        Map<String, Object> result = publishingService.publishApprovedRecords(
                PublishStagedCareersRequest.builder().build(), "admin-1", "admin@skillpilot.io", "127.0.0.1"
        );

        ArgumentCaptor<CareerSkillRequirement> reqCaptor = ArgumentCaptor.forClass(CareerSkillRequirement.class);
        verify(requirementRepository, times(2)).save(reqCaptor.capture());
        List<CareerSkillRequirement> saved = reqCaptor.getAllValues();

        assertThat(saved).extracting(r -> r.getSkill().getId(), CareerSkillRequirement::getRequiredLevel, CareerSkillRequirement::getIsEssential)
                .containsExactly(
                        tuple("skill-python", 4, true),
                        tuple("skill-sql", 3, false)
                );
        assertThat(result.get("createdSkillRequirements")).isEqualTo(2);
        assertThat(result.get("preservedSkillRequirements")).isEqualTo(0);
    }

    @Test
    @DisplayName("P4-D2: Preserves existing manually curated career_skill_requirements on repeated publish")
    void preservesManuallyCuratedSkillRequirements() {
        DataIngestionRun run = runWithVersion("run-onet-311", "31.1");
        Career existingCareer = Career.builder()
                .id("data-analyst").title("Data Analyst")
                .category("Data").description("Existing desc.")
                .demoScope("PRIMARY_DEMO").isActive(true).build();
        Skill sql = skill("skill-sql", "SQL");
        CareerSkillRequirement existingReq = CareerSkillRequirement.builder()
                .id("req-1").career(existingCareer).skill(sql)
                .requiredLevel(5).isEssential(true).build();
        String skillsJson = """
                [{"skillName":"SQL","requiredLevel":2,"isEssential":false}]
                """;
        StagedCareerRecord rec = approvedRecord(
                "15-2051.00", "data-analyst", "Data Analyst",
                "Data", "Existing desc.", "HIGH", skillsJson, run
        );

        when(stagedRecordRepository.findByReviewStatus("APPROVED")).thenReturn(List.of(rec));
        when(careerRepository.findById("data-analyst")).thenReturn(Optional.of(existingCareer));
        when(externalMappingRepository.findByCareerIdAndSourceAndExternalId("data-analyst", "ONET", "15-2051.00"))
                .thenReturn(Optional.empty());
        when(skillRepository.findByNameIgnoreCase("SQL")).thenReturn(Optional.of(sql));
        when(requirementRepository.findByCareerIdAndSkillId("data-analyst", "skill-sql"))
                .thenReturn(Optional.of(existingReq));
        stubCommonPublishSuccess();

        Map<String, Object> result = publishingService.publishApprovedRecords(
                PublishStagedCareersRequest.builder().build(), "admin-1", "admin@skillpilot.io", "127.0.0.1"
        );

        verify(requirementRepository, never()).save(any(CareerSkillRequirement.class));
        assertThat(existingReq.getRequiredLevel()).isEqualTo(5);
        assertThat(existingReq.getIsEssential()).isTrue();
        assertThat(result.get("createdSkillRequirements")).isEqualTo(0);
        assertThat(result.get("preservedSkillRequirements")).isEqualTo(1);
    }

    @Test
    @DisplayName("P4-D2: Rejects invalid skill payload (out-of-range level, unresolved skill, malformed JSON) before committing")
    void rejectsInvalidSkillPayloadsAndAbortsPublish() {
        DataIngestionRun run = runWithVersion("run-onet-311", "31.1");
        when(careerRepository.findById(anyString())).thenReturn(Optional.empty());
        when(careerRepository.findByTitle(anyString())).thenReturn(Optional.empty());
        when(careerRepository.save(any(Career.class))).thenAnswer(inv -> inv.getArgument(0));
        when(externalMappingRepository.findByCareerIdAndSourceAndExternalId(anyString(), anyString(), anyString()))
                .thenReturn(Optional.empty());

        // 1. Malformed JSON
        StagedCareerRecord badJson = approvedRecord("15-1252.00", "c1", "C1", "Software", "D1", "HIGH", "{not-json", run);
        when(stagedRecordRepository.findByReviewStatus("APPROVED")).thenReturn(List.of(badJson));
        assertThatThrownBy(() -> publishingService.publishApprovedRecords(
                PublishStagedCareersRequest.builder().build(), "admin-1", "admin@skillpilot.io", "127.0.0.1"
        )).isInstanceOf(BadRequestException.class).hasMessageContaining("Invalid staged_skills_json");

        // 2. Out-of-range requiredLevel
        StagedCareerRecord badLevel = approvedRecord("15-1252.00", "c2", "C2", "Software", "D2", "HIGH",
                "[{\"skillName\":\"Python\",\"requiredLevel\":9,\"isEssential\":true}]", run);
        when(stagedRecordRepository.findByReviewStatus("APPROVED")).thenReturn(List.of(badLevel));
        assertThatThrownBy(() -> publishingService.publishApprovedRecords(
                PublishStagedCareersRequest.builder().build(), "admin-1", "admin@skillpilot.io", "127.0.0.1"
        )).isInstanceOf(BadRequestException.class).hasMessageContaining("out of range");

        // 3. Unresolved skill
        StagedCareerRecord unresolved = approvedRecord("15-1252.00", "c3", "C3", "Software", "D3", "HIGH",
                "[{\"skillName\":\"UnknownQuantumSkill\",\"requiredLevel\":3,\"isEssential\":true}]", run);
        when(skillRepository.findByNameIgnoreCase("UnknownQuantumSkill")).thenReturn(Optional.empty());
        when(stagedRecordRepository.findByReviewStatus("APPROVED")).thenReturn(List.of(unresolved));
        assertThatThrownBy(() -> publishingService.publishApprovedRecords(
                PublishStagedCareersRequest.builder().build(), "admin-1", "admin@skillpilot.io", "127.0.0.1"
        )).isInstanceOf(BadRequestException.class).hasMessageContaining("Unresolved staged skill");

        // Ensure dataset version and audit log were never written on failed publishes
        verify(datasetVersionRepository, never()).save(any(CareerDatasetVersion.class));
        verify(auditService, never()).record(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("P4-D3: Protects existing career description/category from null or blank staged values and preserves demoScope")
    void protectsExistingCareerFromBlankOverwrites() {
        DataIngestionRun run = runWithVersion("run-onet-311", "31.1");
        Career existingCareer = Career.builder()
                .id("backend-developer").title("Backend Developer")
                .category("Software Engineering")
                .description("Curated backend description.")
                .demoScope("PRIMARY_DEMO")
                .isActive(true)
                .build();
        StagedCareerRecord rec = approvedRecord(
                "15-1252.00", "backend-developer", "Backend Developer",
                "   ", null, "MEDIUM", "[]", run
        );

        when(stagedRecordRepository.findByReviewStatus("APPROVED")).thenReturn(List.of(rec));
        when(careerRepository.findById("backend-developer")).thenReturn(Optional.of(existingCareer));
        when(externalMappingRepository.findByCareerIdAndSourceAndExternalId("backend-developer", "ONET", "15-1252.00"))
                .thenReturn(Optional.empty());
        stubCommonPublishSuccess();

        publishingService.publishApprovedRecords(
                PublishStagedCareersRequest.builder().build(), "admin-1", "admin@skillpilot.io", "127.0.0.1"
        );

        assertThat(existingCareer.getCategory()).isEqualTo("Software Engineering");
        assertThat(existingCareer.getDescription()).isEqualTo("Curated backend description.");
        assertThat(existingCareer.getDemoScope()).isEqualTo("PRIMARY_DEMO");
    }

    @Test
    @DisplayName("P4-D3: Sets explicit safe default demoScope=SECONDARY for newly created careers")
    void setsExplicitSecondaryDemoScopeForNewCareers() {
        DataIngestionRun run = runWithVersion("run-onet-311", "31.1");
        StagedCareerRecord rec = approvedRecord(
                "15-1252.00", "career-new-safe", "New Safe Role",
                "Software", "Valid description.", "HIGH", "[]", run
        );
        when(stagedRecordRepository.findByReviewStatus("APPROVED")).thenReturn(List.of(rec));
        when(careerRepository.findById("career-new-safe")).thenReturn(Optional.empty());
        when(careerRepository.findByTitle("New Safe Role")).thenReturn(Optional.empty());
        when(externalMappingRepository.findByCareerIdAndSourceAndExternalId("career-new-safe", "ONET", "15-1252.00"))
                .thenReturn(Optional.empty());
        stubCommonPublishSuccess();

        publishingService.publishApprovedRecords(
                PublishStagedCareersRequest.builder().build(), "admin-1", "admin@skillpilot.io", "127.0.0.1"
        );

        ArgumentCaptor<Career> captor = ArgumentCaptor.forClass(Career.class);
        verify(careerRepository).save(captor.capture());
        assertThat(captor.getValue().getDemoScope()).isEqualTo("SECONDARY");
    }

    @Test
    @DisplayName("Transaction boundary: publishApprovedRecords is annotated @Transactional")
    void publishApprovedRecordsIsTransactional() throws NoSuchMethodException {
        Method method = CareerMarketPublishingService.class.getMethod(
                "publishApprovedRecords", PublishStagedCareersRequest.class, String.class, String.class, String.class
        );
        assertThat(method.isAnnotationPresent(Transactional.class)).isTrue();
    }
}
