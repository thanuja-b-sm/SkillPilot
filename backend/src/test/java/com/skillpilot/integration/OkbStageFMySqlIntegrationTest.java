package com.skillpilot.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserRole;
import com.skillpilot.entity.okb.*;
import com.skillpilot.repository.CareerExternalMappingRepository;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.okb.*;
import com.skillpilot.security.SecurityUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Phase 2 Stage F: Real MySQL 8.0.42 MockMvc API verification on disposable skillpilot_test.
 * Covers paginated/filtered queries, JOIN FETCH, mapping history, RIASEC retrieval,
 * publication lifecycle & withdrawal, RBAC (401/403/200/201), and server-derived actorId.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("e2e")
@EnabledIfSystemProperty(named = "skillpilot.run.okb.stagef.mysql.tests", matches = "true")
class OkbStageFMySqlIntegrationTest {

    private static final Set<String> ALLOWED_SCHEMAS = Set.of("skillpilot_test", "skillpilot_e2e");

    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Autowired private CareerRepository careerRepo;
    @Autowired private CareerExternalMappingRepository legacyRepo;
    @Autowired private OkbDatasetReleaseRepository releaseRepo;
    @Autowired private OkbRawSourceRecordRepository rawRepo;
    @Autowired private OkbSourceOccupationRepository sourceOccRepo;
    @Autowired private OkbSourceConceptRepository sourceConceptRepo;
    @Autowired private OkbSourceOccConceptRelRepository occConceptRelRepo;
    @Autowired private OkbSourceRiasecProfileRepository sourceRiasecRepo;

    @BeforeEach
    void verifyIsolatedSchema() throws Exception {
        try (Connection conn = dataSource.getConnection()) {
            String catalog = conn.getCatalog();
            if (catalog == null || !ALLOWED_SCHEMAS.contains(catalog.toLowerCase(Locale.ROOT))) {
                throw new IllegalStateException("ABORTING: Refusing to run Stage F MySQL test on '" + catalog + "'");
            }
        }
    }

    @Test
    void mysql8StageFApiQueriesRbacActorAndFullWorkflow() throws Exception {
        Integer maxVersion = jdbcTemplate.queryForObject(
                "SELECT MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE success = 1", Integer.class);
        assertThat(maxVersion).isEqualTo(40);
        assertThat(legacyRepo.count()).isEqualTo(40L);

        String s = UUID.randomUUID().toString().substring(0, 6);
        String adminId = "my-adm-" + s;
        String sha = ("m" + s + "0".repeat(64)).substring(0, 64);

        SecurityUser admin = new SecurityUser(User.builder()
                .id(adminId).email(adminId + "@skillpilot.test").name("MySQL Admin")
                .passwordHash("hash").role(UserRole.ADMIN).isActive(true).build());
        SecurityUser student = new SecurityUser(User.builder()
                .id("my-stu-" + s).email("my-stu-" + s + "@skillpilot.test").name("MySQL Student")
                .passwordHash("hash").role(UserRole.STUDENT).isActive(true).build());

        Career career = careerRepo.saveAndFlush(Career.builder()
                .id("okb-mf-career-" + s).title("MySQL Stage F Career " + s)
                .category("ICT").description("Disposable MySQL API verification career")
                .isActive(true).demoScope("SECONDARY").build());

        OkbDatasetRelease rel = releaseRepo.saveAndFlush(OkbDatasetRelease.builder()
                .id("mfrel-" + s).provider("ONET").version("31.1-mf-" + s).sha256Checksum(sha)
                .releaseDate(LocalDate.of(2026, 2, 1)).importStatus(OkbEnums.ReleaseImportStatus.COMPLETED)
                .recordCount(2).build());

        OkbRawSourceRecord canonRaw = rawRepo.saveAndFlush(OkbRawSourceRecord.builder()
                .id("mfraw-c-" + s).release(rel).sourceFile("occ.csv").sourceRowNumber(1)
                .entityKind("OCCUPATION").externalId("15-1252-" + s).payloadSha256(sha)
                .rawPayloadJson("{}").resolutionStatus(OkbEnums.RawResolutionStatus.CANONICALIZED).build());

        rawRepo.saveAndFlush(OkbRawSourceRecord.builder()
                .id("mfraw-q-" + s).release(rel).sourceFile("occ.csv").sourceRowNumber(2)
                .entityKind("OCCUPATION").externalId("15-1252-" + s).payloadSha256(sha)
                .rawPayloadJson("{}").resolutionStatus(OkbEnums.RawResolutionStatus.CONFLICT_QUARANTINED)
                .quarantineReason("Substantive conflict").build());

        OkbSourceOccupation occ = sourceOccRepo.saveAndFlush(OkbSourceOccupation.builder()
                .id("mfocc-" + s).release(rel).externalId("15-1252-" + s).canonicalRawRecord(canonRaw)
                .preferredLabel("MySQL Software Dev " + s).classificationCode("15-1252.00")
                .classificationScheme("ONET_SOC").build());

        OkbSourceConcept concept = sourceConceptRepo.saveAndFlush(OkbSourceConcept.builder()
                .id("mfcon-" + s).release(rel).externalId("2.B.3.e-" + s).canonicalRawRecord(canonRaw)
                .preferredLabel("MySQL Programming " + s).conceptKind(OkbEnums.ConceptKind.SKILL).build());

        occConceptRelRepo.saveAndFlush(OkbSourceOccConceptRel.builder()
                .id("mfreloc-" + s).release(rel).sourceOccupation(occ).sourceConcept(concept)
                .relationType(OkbEnums.OccConceptRelationType.ESSENTIAL)
                .onetImportance(new BigDecimal("4.50")).onetLevel(new BigDecimal("5.00")).build());

        OkbSourceRiasecProfile srp = sourceRiasecRepo.saveAndFlush(OkbSourceRiasecProfile.builder()
                .id("mfsrp-" + s).release(rel).sourceOccupation(occ)
                .rScore(new BigDecimal("3.00")).iScore(new BigDecimal("6.00")).aScore(new BigDecimal("2.50"))
                .sScore(new BigDecimal("2.00")).eScore(new BigDecimal("2.00")).cScore(new BigDecimal("5.00"))
                .scaleName("Occupational Interests").dateUpdated("02/2026").sourceRawRecord(canonRaw).build());

        // 1. RBAC checks on real MySQL-backed app
        mockMvc.perform(get("/api/admin/okb/releases")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/okb/releases").with(user(student))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/mappings/careers").with(user(admin))).andExpect(status().isOk());

        // 2. Filtered & paginated read queries on real MySQL 8
        mockMvc.perform(get("/api/admin/okb/releases").param("provider", "ONET").param("importStatus", "COMPLETED")
                        .with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(25));
        mockMvc.perform(get("/api/admin/okb/conflicts").param("releaseId", rel.getId()).with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/admin/okb/source/occupations")
                        .param("releaseId", rel.getId()).param("classificationPrefix", "15-").param("q", s)
                        .with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/admin/okb/source/concepts")
                        .param("releaseId", rel.getId()).param("conceptKind", "SKILL").param("q", s)
                        .with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/admin/okb/source/occupations/" + occ.getId() + "/concepts").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].conceptPreferredLabel").value("MySQL Programming " + s));
        mockMvc.perform(get("/api/admin/okb/source/occupations/" + occ.getId() + "/riasec").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.iScore").value(6.0));

        // 3. Full curation -> RIASEC -> publication -> withdrawal -> audit workflow on real MySQL 8
        MvcResult mapRes = mockMvc.perform(post("/api/admin/okb/mappings/occupations").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"careerId":"%s","sourceOccId":"%s","provider":"ONET",
                                 "externalId":"15-1252-%s","sourceVersion":"31.1",
                                 "mappingType":"DIRECT","confidence":"HIGH","rationale":"MySQL API test"}
                                """.formatted(career.getId(), occ.getId(), s)))
                .andExpect(status().isCreated()).andReturn();
        JsonNode mapNode = objectMapper.readTree(mapRes.getResponse().getContentAsString());
        String mapId = mapNode.get("id").asText();
        String mapKey = mapNode.get("mappingKey").asText();

        mockMvc.perform(post("/api/admin/okb/mappings/occupations/" + mapId + "/approve").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rationale\":\"Approved on MySQL\",\"mappingType\":\"DIRECT\",\"confidence\":\"HIGH\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewedBy").value(adminId));

        mockMvc.perform(get("/api/admin/okb/mappings/occupations/history/" + mapKey).with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(mapId));

        MvcResult rRes = mockMvc.perform(post("/api/admin/okb/riasec/careers/" + career.getId() + "/direct")
                        .with(user(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sourceRiasecProfileId":"%s","derivationMethod":"DIRECT_SOURCE","rationale":"MySQL RIASEC"}
                                """.formatted(srp.getId())))
                .andExpect(status().isCreated()).andReturn();
        String rId = objectMapper.readTree(rRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/admin/okb/riasec/" + rId + "/approve").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rationale\":\"Approved\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approvedBy").value(adminId));

        MvcResult pRes = mockMvc.perform(post("/api/admin/okb/publications/careers/" + career.getId())
                        .with(user(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rationale\":\"Draft\"}"))
                .andExpect(status().isCreated()).andReturn();
        String pubId = objectMapper.readTree(pRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/admin/okb/publications/" + pubId + "/submit").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rationale\":\"Submit\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/okb/publications/" + pubId + "/approve").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rationale\":\"Approve\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/okb/publications/" + pubId + "/publish").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rationale\":\"Publish\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.snapshotSha256").isString());

        mockMvc.perform(get("/api/admin/okb/publications/careers/" + career.getId() + "/current").with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publication.id").value(pubId));

        mockMvc.perform(post("/api/admin/okb/publications/" + pubId + "/withdraw").with(user(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rationale\":\"Withdraw\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicationStatus").value("WITHDRAWN"));

        mockMvc.perform(get("/api/admin/okb/publications/careers/" + career.getId() + "/current").with(user(admin)))
                .andExpect(status().isNotFound());

        MvcResult auditRes = mockMvc.perform(get("/api/admin/okb/audit")
                        .param("entityType", "OKB_CAREER_PUBLICATION").param("entityId", pubId)
                        .with(user(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5))
                .andReturn();
        for (JsonNode ev : objectMapper.readTree(auditRes.getResponse().getContentAsString()).get("content")) {
            assertThat(ev.get("actorId").asText()).isEqualTo(adminId);
        }
    }
}
