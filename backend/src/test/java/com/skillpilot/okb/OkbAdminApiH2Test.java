package com.skillpilot.okb;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserRole;
import com.skillpilot.entity.okb.*;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.okb.*;
import com.skillpilot.security.SecurityUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Phase 2 Stage F.4: Full MockMvc RBAC, validation, error contract, pagination,
 * actor-derivation, legacy route isolation, and end-to-end curation/publication API test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OkbAdminApiH2Test {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Autowired private CareerRepository careerRepo;
    @Autowired private OkbDatasetReleaseRepository releaseRepo;
    @Autowired private OkbRawSourceRecordRepository rawRepo;
    @Autowired private OkbSourceOccupationRepository sourceOccRepo;
    @Autowired private OkbSourceConceptRepository sourceConceptRepo;
    @Autowired private OkbSourceOccConceptRelRepository occConceptRelRepo;
    @Autowired private OkbSourceRiasecProfileRepository sourceRiasecRepo;

    private SecurityUser adminUser(String id) {
        return new SecurityUser(User.builder()
                .id(id)
                .email(id + "@skillpilot.test")
                .name("Admin " + id)
                .passwordHash("hash")
                .role(UserRole.ADMIN)
                .isActive(true)
                .build());
    }

    private SecurityUser studentUser(String id) {
        return new SecurityUser(User.builder()
                .id(id)
                .email(id + "@skillpilot.test")
                .name("Student " + id)
                .passwordHash("hash")
                .role(UserRole.STUDENT)
                .isActive(true)
                .build());
    }

    private record Fixture(
            OkbDatasetRelease release,
            OkbRawSourceRecord conflictRecord,
            OkbSourceOccupation sourceOcc,
            OkbSourceConcept sourceConcept,
            OkbSourceRiasecProfile sourceRiasec
    ) {}

    private Fixture seedFixture(String suffix) {
        String sha = ("f" + suffix + "0".repeat(64)).substring(0, 64);
        OkbDatasetRelease rel = releaseRepo.saveAndFlush(OkbDatasetRelease.builder()
                .id("frel-" + suffix).provider("ONET").version("31.1-f-" + suffix)
                .sha256Checksum(sha).releaseDate(LocalDate.of(2026, 2, 1))
                .importStatus(OkbEnums.ReleaseImportStatus.COMPLETED).recordCount(3).build());

        OkbRawSourceRecord canonRaw = rawRepo.saveAndFlush(OkbRawSourceRecord.builder()
                .id("fraw-ok-" + suffix).release(rel).sourceFile("occ.csv").sourceRowNumber(1)
                .entityKind("OCCUPATION").externalId("15-1252-" + suffix).payloadSha256(sha)
                .rawPayloadJson("{\"title\":\"Software Developer\"}")
                .resolutionStatus(OkbEnums.RawResolutionStatus.CANONICALIZED).build());

        OkbRawSourceRecord conflictRaw = rawRepo.saveAndFlush(OkbRawSourceRecord.builder()
                .id("fraw-cf-" + suffix).release(rel).sourceFile("occ.csv").sourceRowNumber(2)
                .entityKind("OCCUPATION").externalId("15-1252-" + suffix).payloadSha256(sha)
                .rawPayloadJson("{\"title\":\"Conflicting Title\"}")
                .resolutionStatus(OkbEnums.RawResolutionStatus.CONFLICT_QUARANTINED)
                .quarantineReason("Substantive payload mismatch").build());

        OkbSourceOccupation occ = sourceOccRepo.saveAndFlush(OkbSourceOccupation.builder()
                .id("focc-" + suffix).release(rel).externalId("15-1252-" + suffix)
                .canonicalRawRecord(canonRaw).preferredLabel("Software Developer " + suffix)
                .classificationCode("15-1252.00").classificationScheme("ONET_SOC").build());

        OkbSourceConcept concept = sourceConceptRepo.saveAndFlush(OkbSourceConcept.builder()
                .id("fcon-" + suffix).release(rel).externalId("2.B.3.e-" + suffix)
                .canonicalRawRecord(canonRaw).preferredLabel("Programming " + suffix)
                .conceptKind(OkbEnums.ConceptKind.SKILL).build());

        occConceptRelRepo.saveAndFlush(OkbSourceOccConceptRel.builder()
                .id("freloc-" + suffix).release(rel).sourceOccupation(occ).sourceConcept(concept)
                .relationType(OkbEnums.OccConceptRelationType.ESSENTIAL)
                .onetImportance(new BigDecimal("4.25")).onetLevel(new BigDecimal("5.00")).build());

        OkbSourceRiasecProfile riasec = sourceRiasecRepo.saveAndFlush(OkbSourceRiasecProfile.builder()
                .id("fsrp-" + suffix).release(rel).sourceOccupation(occ)
                .rScore(new BigDecimal("2.10")).iScore(new BigDecimal("5.90")).aScore(new BigDecimal("2.20"))
                .sScore(new BigDecimal("1.80")).eScore(new BigDecimal("2.40")).cScore(new BigDecimal("4.60"))
                .scaleName("Occupational Interests").dateUpdated("02/2026").sourceRawRecord(canonRaw).build());

        return new Fixture(rel, conflictRaw, occ, concept, riasec);
    }

    @Test
    void rbacMatrixAndLegacyRouteIsolation() throws Exception {
        SecurityUser student = studentUser("stu-" + UUID.randomUUID().toString().substring(0, 6));
        SecurityUser admin = adminUser("adm-" + UUID.randomUUID().toString().substring(0, 6));

        // Anonymous -> 401
        mockMvc.perform(get("/api/admin/okb/releases")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/okb/conflicts")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/okb/audit")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admin/okb/mappings/occupations")
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admin/okb/publications/careers/backend-developer")
                .contentType(MediaType.APPLICATION_JSON).content("{\"rationale\":\"x\"}")).andExpect(status().isUnauthorized());

        // Student (ROLE_USER) -> 403
        mockMvc.perform(get("/api/admin/okb/releases").with(user(student))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/okb/conflicts").with(user(student))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/okb/source/occupations").with(user(student))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/okb/source/concepts").with(user(student))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/okb/audit").with(user(student))).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/okb/mappings/occupations").with(user(student))
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/okb/publications/careers/backend-developer").with(user(student))
                .contentType(MediaType.APPLICATION_JSON).content("{\"rationale\":\"x\"}")).andExpect(status().isForbidden());

        // Legacy /api/admin/mappings route remains intact and isolated
        mockMvc.perform(get("/api/admin/mappings/careers").with(user(student))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/mappings/careers").with(user(admin))).andExpect(status().isOk());
    }

    @Test
    void readEndpointsPaginationBoundsValidationAnd404s() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 6);
        SecurityUser admin = adminUser("adm-r-" + s);
        Fixture fx = seedFixture(s);

        // Releases & detail
        mockMvc.perform(get("/api/admin/okb/releases").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(25))
                .andExpect(jsonPath("$.content").isArray());
        mockMvc.perform(get("/api/admin/okb/releases/" + fx.release().getId()).with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("ONET"));
        mockMvc.perform(get("/api/admin/okb/releases/does-not-exist").with(user(admin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        // Conflicts (defaults to CONFLICT_QUARANTINED)
        mockMvc.perform(get("/api/admin/okb/conflicts")
                        .param("releaseId", fx.release().getId()).with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(fx.conflictRecord().getId()))
                .andExpect(jsonPath("$.content[0].resolutionStatus").value("CONFLICT_QUARANTINED"));

        // Source occupation, concepts, RIASEC
        mockMvc.perform(get("/api/admin/okb/source/occupations")
                        .param("releaseId", fx.release().getId())
                        .param("q", s).with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/admin/okb/source/occupations/" + fx.sourceOcc().getId() + "/concepts").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/admin/okb/source/occupations/" + fx.sourceOcc().getId() + "/riasec").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.iScore").value(5.9));
        mockMvc.perform(get("/api/admin/okb/source/concepts/does-not-exist").with(user(admin)))
                .andExpect(status().isNotFound());

        // Pagination limit enforcement
        mockMvc.perform(get("/api/admin/okb/source/occupations").param("size", "0").with(user(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        mockMvc.perform(get("/api/admin/okb/source/occupations").param("size", "101").with(user(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        mockMvc.perform(get("/api/admin/okb/audit").param("page", "-1").with(user(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        // Validation error (400) for missing rationale
        mockMvc.perform(post("/api/admin/okb/publications/careers/backend-developer").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rationale\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // Deferred conflict-resolution write & legacy backfill endpoints do not exist (no write conflict service)
        mockMvc.perform(post("/api/admin/okb/conflicts/" + fx.conflictRecord().getId() + "/resolve").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rationale\":\"attempt\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void fullEndToEndCurationPublicationWithdrawalAndAuditWorkflow() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 6);
        String adminId = "adm-wf-" + s;
        SecurityUser admin = adminUser(adminId);
        Fixture fx = seedFixture(s);
        Career career = careerRepo.saveAndFlush(Career.builder()
                .id("okb-f-career-" + s)
                .title("OKB Stage F Career " + s)
                .category("ICT")
                .description("Isolated Stage F API workflow test career")
                .isActive(true)
                .demoScope("SECONDARY")
                .build());
        String careerId = career.getId();

        // 0. Candidate generation
        mockMvc.perform(post("/api/admin/okb/candidates/generate").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "careerId": "%s",
                                  "releaseId": "%s",
                                  "includeExtendedScope": false,
                                  "maxResults": 10
                                }
                                """.formatted(careerId, fx.release().getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        // 1. Create occupation mapping (attempt to spoof reviewedBy/actorId in payload — must be ignored)
        MvcResult createMapRes = mockMvc.perform(post("/api/admin/okb/mappings/occupations").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "careerId": "%s",
                                  "sourceOccId": "%s",
                                  "provider": "ONET",
                                  "externalId": "15-1252-wf-%s",
                                  "sourceVersion": "31.1",
                                  "mappingType": "DIRECT",
                                  "confidence": "HIGH",
                                  "rationale": "Stage F E2E mapping",
                                  "actorId": "spoofed-attacker"
                                }
                                """.formatted(careerId, fx.sourceOcc().getId(), s)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewStatus").value("PENDING_REVIEW"))
                .andReturn();
        JsonNode mapNode = objectMapper.readTree(createMapRes.getResponse().getContentAsString());
        String mappingId = mapNode.get("id").asText();
        String mappingKey = mapNode.get("mappingKey").asText();

        // Duplicate logical mapping key -> 409 Conflict
        mockMvc.perform(post("/api/admin/okb/mappings/occupations").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "careerId": "%s",
                                  "sourceOccId": "%s",
                                  "provider": "ONET",
                                  "externalId": "15-1252-wf-%s",
                                  "sourceVersion": "31.1",
                                  "mappingType": "DIRECT",
                                  "confidence": "HIGH",
                                  "rationale": "duplicate"
                                }
                                """.formatted(careerId, fx.sourceOcc().getId(), s)))
                .andExpect(status().isConflict());

        // 2. Approve occupation mapping (verify actorId recorded from authenticated SecurityUser)
        mockMvc.perform(post("/api/admin/okb/mappings/occupations/" + mappingId + "/approve").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "rationale": "Verified direct match",
                                  "mappingType": "DIRECT",
                                  "confidence": "HIGH"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("APPROVED"))
                .andExpect(jsonPath("$.reviewedBy").value(adminId));

        // Double approve -> 409 Conflict
        mockMvc.perform(post("/api/admin/okb/mappings/occupations/" + mappingId + "/approve").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "rationale": "Second approve attempt",
                                  "mappingType": "DIRECT",
                                  "confidence": "HIGH"
                                }
                                """))
                .andExpect(status().isConflict());

        // Mapping history
        mockMvc.perform(get("/api/admin/okb/mappings/occupations/history/" + mappingKey).with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(mappingId));

        // 3. Curate direct RIASEC profile
        MvcResult createRiasecRes = mockMvc.perform(post("/api/admin/okb/riasec/careers/" + careerId + "/direct").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sourceRiasecProfileId": "%s",
                                  "derivationMethod": "DIRECT_SOURCE",
                                  "rationale": "Direct O*NET 31.1 interest vector"
                                }
                                """.formatted(fx.sourceRiasec().getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewStatus").value("PENDING_REVIEW"))
                .andReturn();
        String riasecId = objectMapper.readTree(createRiasecRes.getResponse().getContentAsString()).get("id").asText();

        // 4. Approve RIASEC profile
        mockMvc.perform(post("/api/admin/okb/riasec/" + riasecId + "/approve").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rationale\":\"Approved curated vector\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("APPROVED"))
                .andExpect(jsonPath("$.approvedBy").value(adminId));

        // 5. Create DRAFT publication
        MvcResult draftRes = mockMvc.perform(post("/api/admin/okb/publications/careers/" + careerId).with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rationale\":\"Stage F E2E publication draft\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.publicationStatus").value("DRAFT"))
                .andExpect(jsonPath("$.actorId").value(adminId))
                .andReturn();
        String pubId = objectMapper.readTree(draftRes.getResponse().getContentAsString()).get("id").asText();

        // Publish directly from DRAFT -> 409 Conflict
        mockMvc.perform(post("/api/admin/okb/publications/" + pubId + "/publish").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rationale\":\"Skip lifecycle attempt\"}"))
                .andExpect(status().isConflict());

        // Submit -> Approve -> Publish
        mockMvc.perform(post("/api/admin/okb/publications/" + pubId + "/submit").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rationale\":\"Ready for review\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicationStatus").value("PENDING_REVIEW"));

        mockMvc.perform(post("/api/admin/okb/publications/" + pubId + "/approve").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rationale\":\"Approved for publication\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicationStatus").value("APPROVED"));

        mockMvc.perform(post("/api/admin/okb/publications/" + pubId + "/publish").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rationale\":\"Publish snapshot\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicationStatus").value("PUBLISHED"))
                .andExpect(jsonPath("$.isCurrentPublished").value(true))
                .andExpect(jsonPath("$.snapshotSha256").isString())
                .andExpect(jsonPath("$.actorId").value(adminId));

        // 6. Inspect current publication
        mockMvc.perform(get("/api/admin/okb/publications/careers/" + careerId + "/current").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publication.id").value(pubId))
                .andExpect(jsonPath("$.riasecProfile.id").value(riasecId))
                .andExpect(jsonPath("$.approvedMappings").isArray());

        // 7. Withdraw publication
        mockMvc.perform(post("/api/admin/okb/publications/" + pubId + "/withdraw").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rationale\":\"Withdraw after E2E verification\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicationStatus").value("WITHDRAWN"))
                .andExpect(jsonPath("$.isCurrentPublished").value(false));

        // Current publication is now 404
        mockMvc.perform(get("/api/admin/okb/publications/careers/" + careerId + "/current").with(user(admin)))
                .andExpect(status().isNotFound());

        // 8. Inspect audit trail for publication & mapping — verify authenticated adminId (never spoofed)
        MvcResult auditPubRes = mockMvc.perform(get("/api/admin/okb/audit")
                        .param("entityType", "OKB_CAREER_PUBLICATION")
                        .param("entityId", pubId).with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5))
                .andReturn();
        JsonNode auditPub = objectMapper.readTree(auditPubRes.getResponse().getContentAsString()).get("content");
        for (JsonNode ev : auditPub) {
            assertThat(ev.get("actorId").asText()).isEqualTo(adminId);
        }

        MvcResult auditMapRes = mockMvc.perform(get("/api/admin/okb/audit")
                        .param("entityType", "OKB_OCCUPATION_MAPPING")
                        .param("entityId", mappingId).with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andReturn();
        JsonNode auditMap = objectMapper.readTree(auditMapRes.getResponse().getContentAsString()).get("content");
        for (JsonNode ev : auditMap) {
            assertThat(ev.get("actorId").asText()).isEqualTo(adminId);
            assertThat(ev.get("actorId").asText()).isNotEqualTo("spoofed-attacker");
        }
    }

    @Test
    void exceptionMappingStrictlyDistinguishes400From404() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 6);
        SecurityUser admin = adminUser("adm-ex-" + s);
        Fixture fx = seedFixture(s);

        // Unit check: IllegalArgumentException containing "not found" MUST map to 400 BAD_REQUEST, never 404
        var handler = new com.skillpilot.controller.okb.OkbAdminExceptionHandler();
        var req = new org.springframework.mock.web.MockHttpServletRequest("POST", "/api/admin/okb/test");
        var resp = handler.handleIllegalArgument(
                new IllegalArgumentException("Invalid rationale: phrase 'not found' is not an ID lookup"), req);
        assertThat(resp.getStatusCode().value()).isEqualTo(400);
        assertThat(resp.getBody()).isNotNull();
        assertThat(resp.getBody().getCode()).isEqualTo("BAD_REQUEST");

        // Missing resources on write endpoints -> explicit ResourceNotFoundException -> 404
        mockMvc.perform(post("/api/admin/okb/mappings/occupations/non-existent-map/approve").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rationale\":\"ok\",\"mappingType\":\"DIRECT\",\"confidence\":\"HIGH\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(post("/api/admin/okb/riasec/non-existent-riasec/approve").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rationale\":\"ok\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(post("/api/admin/okb/publications/careers/non-existent-career").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rationale\":\"ok\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        // Invalid composite weights (existing source profile IDs, duplicate/bad sum) -> 400 BAD_REQUEST
        mockMvc.perform(post("/api/admin/okb/riasec/careers/software-engineer/composite").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "weightedSources": [
                                    {"sourceRiasecProfileId": "%s", "weight": 0.40},
                                    {"sourceRiasecProfileId": "%s", "weight": 0.40}
                                  ],
                                  "rationale": "Bad weights test"
                                }
                                """.formatted(fx.sourceRiasec().getId(), fx.sourceRiasec().getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }
}
