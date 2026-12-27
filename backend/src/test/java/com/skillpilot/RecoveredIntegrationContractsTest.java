package com.skillpilot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.request.CareerAliasRequest;
import com.skillpilot.dto.request.CareerEducationRequest;
import com.skillpilot.dto.request.CareerExternalMappingRequest;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserRole;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.security.JwtTokenProvider;
import com.skillpilot.security.SecurityUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RecoveredIntegrationContractsTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CareerRepository careerRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private String adminToken;
    private String studentToken;
    private Career sampleCareer;

    @BeforeEach
    void setUp() {
        User admin = userRepository.save(User.builder()
                .id(UUID.randomUUID().toString())
                .name("Principal Admin")
                .email("principal.system.administrator@skillpilot.enterprise.example")
                .passwordHash(passwordEncoder.encode("AdminPass123!"))
                .role(UserRole.ADMIN)
                .isActive(true)
                .isVerified(true)
                .build());

        User student = userRepository.save(User.builder()
                .id(UUID.randomUUID().toString())
                .name("Student User")
                .email("student.verify@skillpilot.enterprise.example")
                .passwordHash(passwordEncoder.encode("StudentPass123!"))
                .role(UserRole.STUDENT)
                .isActive(true)
                .isVerified(true)
                .build());

        SecurityUser adminPrincipal = new SecurityUser(admin);
        adminToken = jwtTokenProvider.generateToken(
                new UsernamePasswordAuthenticationToken(adminPrincipal, null, adminPrincipal.getAuthorities()));

        SecurityUser studentPrincipal = new SecurityUser(student);
        studentToken = jwtTokenProvider.generateToken(
                new UsernamePasswordAuthenticationToken(studentPrincipal, null, studentPrincipal.getAuthorities()));

        sampleCareer = careerRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Expected seeded golden careers from Flyway migrations"));
    }

    @Test
    @DisplayName("Admin ingestion, mapping, and operations endpoints enforce authentication and ADMIN role")
    void adminEndpointsRejectAnonymousAndStudentUsers() throws Exception {
        mockMvc.perform(get("/api/admin/operations/health"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/admin/mappings/careers")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/ingestion/sources")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/operations/health")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apiStatus").value("HEALTHY"));
    }

    @Test
    @DisplayName("AdminExternalMappingController serializes career mappings and aliases cleanly under open-in-view=false")
    void externalMappingsAndAliasesSerializeWithoutLazyException() throws Exception {
        CareerExternalMappingRequest mappingReq = CareerExternalMappingRequest.builder()
                .careerId(sampleCareer.getId())
                .source("ONET")
                .externalId("15-1252.99")
                .sourceVersion("31.0")
                .mappingConfidence("HIGH")
                .build();

        mockMvc.perform(post("/api/admin/mappings/careers")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(mappingReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.careerId").value(sampleCareer.getId()))
                .andExpect(jsonPath("$.careerTitle").value(sampleCareer.getTitle()))
                .andExpect(jsonPath("$.externalId").value("15-1252.99"));

        mockMvc.perform(get("/api/admin/mappings/careers?careerId=" + sampleCareer.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].externalId", hasItem("15-1252.99")));

        CareerAliasRequest aliasReq = CareerAliasRequest.builder()
                .careerId(sampleCareer.getId())
                .aliasTitle("Principal Platform Engineer")
                .source("MANUAL_ADMIN")
                .build();

        mockMvc.perform(post("/api/admin/mappings/aliases")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(aliasReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.aliasTitle").value("Principal Platform Engineer"))
                .andExpect(jsonPath("$.careerTitle").value(sampleCareer.getTitle()));
    }

    @Test
    @DisplayName("Questionnaire skill mappings include mapping id for admin deletion")
    void questionnaireOptionsExposeSkillMappingIds() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/admin/questionnaire")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode questions = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(questions.isArray()).isTrue();
        assertThat(questions.size()).isGreaterThan(0);

        boolean foundMappingId = false;
        for (JsonNode q : questions) {
            for (JsonNode opt : q.path("options")) {
                for (JsonNode mapping : opt.path("associatedSkills")) {
                    assertThat(mapping.path("id").asText()).isNotBlank();
                    foundMappingId = true;
                }
            }
        }
        assertThat(foundMappingId).isTrue();
    }

    @Test
    @DisplayName("V30 widened actor columns allow long admin emails in maintenance state")
    void maintenanceModePersistsLongAdminEmailWithoutTruncation() throws Exception {
        try {
            mockMvc.perform(post("/api/admin/operations/maintenance")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isMaintenanceMode\":true,\"message\":\"Scheduled maintenance window\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.isMaintenanceMode").value(true))
                    .andExpect(jsonPath("$.updatedBy").value("principal.system.administrator@skillpilot.enterprise.example"));
        } finally {
            mockMvc.perform(post("/api/admin/operations/maintenance")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"isMaintenanceMode\":false,\"message\":\"Operational\"}"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("CSV market-import upload-text accepts raw text/plain CSV and Education preserves fractional score")
    void csvTextPreviewAndFractionalEducationScoreWork() throws Exception {
        String rawCsv = "id,title,category,description\ncloud-ops-test,Cloud Ops Engineer,Infrastructure,Operates cloud workloads\n";
        mockMvc.perform(post("/api/admin/market-import/upload-text?type=CAREERS&apply=false")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content(rawCsv))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRows").value(1))
                .andExpect(jsonPath("$.valid").value(true));

        CareerEducationRequest eduReq = CareerEducationRequest.builder()
                .fieldOfStudy("Distributed Computing")
                .relevanceTier("TRANSFERABLE")
                .relevanceScore(0.85)
                .build();

        mockMvc.perform(post("/api/admin/careers/" + sampleCareer.getId() + "/education")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(eduReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.relevanceScore").value(0.85));
    }
}
