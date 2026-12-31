package com.skillpilot.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.request.UserStatusUpdateRequest;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserRole;
import com.skillpilot.repository.PasswordResetCodeRepository;
import com.skillpilot.repository.RoadmapRepository;
import com.skillpilot.repository.SupportTicketRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.repository.UserTargetCareerRepository;
import com.skillpilot.security.SecurityUser;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AdminUserDirectorySerializationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void activeUserSummaryAndDetailSerializeIsActiveAndIsVerified() throws Exception {
        AdminUserManagementService.AdminUserSummary summary = AdminUserManagementService.AdminUserSummary.builder()
                .id("u-1")
                .name("QA Admin")
                .email("admin@example.test")
                .role("ADMIN")
                .isActive(true)
                .isVerified(true)
                .build();
        JsonNode sNode = objectMapper.readTree(objectMapper.writeValueAsString(summary));
        assertThat(sNode.has("isActive")).isTrue();
        assertThat(sNode.get("isActive").asBoolean()).isTrue();
        assertThat(sNode.has("isVerified")).isTrue();
        assertThat(sNode.get("isVerified").asBoolean()).isTrue();

        AdminUserManagementService.AdminUserDetail detail = AdminUserManagementService.AdminUserDetail.builder()
                .id("u-2")
                .name("Disabled Student")
                .email("disabled@example.test")
                .role("STUDENT")
                .isActive(false)
                .isVerified(true)
                .build();
        JsonNode dNode = objectMapper.readTree(objectMapper.writeValueAsString(detail));
        assertThat(dNode.has("isActive")).isTrue();
        assertThat(dNode.get("isActive").asBoolean()).isFalse();
        assertThat(dNode.get("isVerified").asBoolean()).isTrue();
    }

    @Test
    void securityUserReflectsAuthoritativeIsActiveFlag() {
        User active = User.builder().id("a").email("a@example.test").passwordHash("h").role(UserRole.STUDENT).isActive(true).build();
        SecurityUser activeSu = new SecurityUser(active);
        assertThat(activeSu.isEnabled()).isTrue();
        assertThat(activeSu.isAccountNonLocked()).isTrue();

        User disabled = User.builder().id("d").email("d@example.test").passwordHash("h").role(UserRole.STUDENT).isActive(false).build();
        SecurityUser disabledSu = new SecurityUser(disabled);
        assertThat(disabledSu.isEnabled()).isFalse();
        assertThat(disabledSu.isAccountNonLocked()).isFalse();
    }

    @Test
    void statusUpdateRequestDeserializesIsActiveExplicitly() throws Exception {
        UserStatusUpdateRequest reqTrue = objectMapper.readValue("{\"isActive\":true}", UserStatusUpdateRequest.class);
        assertThat(reqTrue.getIsActive()).isTrue();
        UserStatusUpdateRequest reqFalse = objectMapper.readValue("{\"isActive\":false}", UserStatusUpdateRequest.class);
        assertThat(reqFalse.getIsActive()).isFalse();
    }

    @Test
    void reactivateAndDeactivatePersistStatusPreserveCredentialsAndSkipDuplicateAudit() {
        UserRepository userRepo = mock(UserRepository.class);
        UserTargetCareerRepository targetRepo = mock(UserTargetCareerRepository.class);
        RoadmapRepository roadmapRepo = mock(RoadmapRepository.class);
        SupportTicketRepository ticketRepo = mock(SupportTicketRepository.class);
        PasswordResetCodeRepository resetRepo = mock(PasswordResetCodeRepository.class);
        AdminAuditService audit = mock(AdminAuditService.class);
        EmailService email = mock(EmailService.class);

        AdminUserManagementService svc = new AdminUserManagementService(
                userRepo, targetRepo, roadmapRepo, ticketRepo, resetRepo, audit, email);

        User admin = User.builder().id("adm-1").email("admin@example.test").role(UserRole.ADMIN).isActive(true).isVerified(true).build();
        User student = User.builder().id("stu-1").name("Student").email("s@example.test")
                .passwordHash("hashed-pw").role(UserRole.STUDENT).isActive(false).isVerified(false).build();

        when(userRepo.findById("stu-1")).thenReturn(Optional.of(student));
        when(targetRepo.findById("stu-1")).thenReturn(Optional.empty());
        when(roadmapRepo.findByUserIdOrderByCreatedAtDesc("stu-1")).thenReturn(List.of());
        when(ticketRepo.findByUserIdOrderByCreatedAtDesc("stu-1")).thenReturn(List.of());

        // Disabled -> Reactivate
        var reactivated = svc.setUserActive("stu-1", true, admin, "127.0.0.1");
        assertThat(reactivated.isActive()).isTrue();
        assertThat(student.getIsActive()).isTrue();
        assertThat(student.getRole()).isEqualTo(UserRole.STUDENT);
        assertThat(student.getPasswordHash()).isEqualTo("hashed-pw");
        assertThat(student.getIsVerified()).isFalse();
        verify(audit, times(1)).record(any(), any(), eq("USER_ENABLE"), any(), eq("stu-1"), any(), any(), eq("SUCCESS"), any());

        // Repeated Reactivate -> idempotent, no duplicate audit event
        svc.setUserActive("stu-1", true, admin, "127.0.0.1");
        verify(audit, times(1)).record(any(), any(), eq("USER_ENABLE"), any(), eq("stu-1"), any(), any(), eq("SUCCESS"), any());

        // Active -> Deactivate
        var deactivated = svc.setUserActive("stu-1", false, admin, "127.0.0.1");
        assertThat(deactivated.isActive()).isFalse();
        assertThat(student.getIsActive()).isFalse();
        verify(audit, times(1)).record(any(), any(), eq("USER_DISABLE"), any(), eq("stu-1"), any(), any(), eq("SUCCESS"), any());
    }
}
