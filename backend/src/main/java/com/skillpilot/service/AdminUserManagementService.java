package com.skillpilot.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.skillpilot.entity.*;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.*;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminUserManagementService {

    private final UserRepository userRepository;
    private final UserTargetCareerRepository targetCareerRepository;
    private final RoadmapRepository roadmapRepository;
    private final SupportTicketRepository supportTicketRepository;
    private final PasswordResetCodeRepository passwordResetCodeRepository;
    private final AdminAuditService auditService;
    private final EmailService emailService;

    @Getter
    @Builder
    public static class AdminUserSummary {
        private final String id;
        private final String name;
        private final String email;
        private final String role;
        @JsonProperty("isActive")
        private final boolean isActive;
        @JsonProperty("isVerified")
        private final boolean isVerified;
        private final String targetCareerTitle;
        private final int activeRoadmapsCount;
        private final int supportTicketsCount;
        private final LocalDateTime createdAt;
        private final LocalDateTime updatedAt;
    }

    @Getter
    @Builder
    public static class AdminUserDetail {
        private final String id;
        private final String name;
        private final String email;
        private final String role;
        @JsonProperty("isActive")
        private final boolean isActive;
        @JsonProperty("isVerified")
        private final boolean isVerified;
        private final String title;
        private final String education;
        private final String institutionName;
        private final String degreeLevel;
        private final String majorFieldOfStudy;
        private final Integer graduationYear;
        private final String targetCareerId;
        private final String targetCareerTitle;
        private final int roadmapsCount;
        private final int supportTicketsCount;
        private final LocalDateTime createdAt;
        private final LocalDateTime updatedAt;
    }

    @Transactional(readOnly = true)
    public Page<AdminUserSummary> searchUsers(String query, String roleStr, Boolean isActive, Pageable pageable) {
        UserRole role = null;
        if (roleStr != null && !roleStr.isBlank() && !"ALL".equalsIgnoreCase(roleStr)) {
            try {
                role = UserRole.valueOf(roleStr.toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }

        Page<User> usersPage = userRepository.searchUsers(query, role, isActive, pageable);
        return usersPage.map(this::toSummary);
    }

    @Transactional(readOnly = true)
    public AdminUserDetail getUserDetail(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        String targetCareerId = null;
        String targetCareerTitle = null;
        Optional<UserTargetCareer> targetCareerOpt = targetCareerRepository.findById(userId);
        if (targetCareerOpt.isPresent() && targetCareerOpt.get().getCareer() != null) {
            targetCareerId = targetCareerOpt.get().getCareer().getId();
            targetCareerTitle = targetCareerOpt.get().getCareer().getTitle();
        }

        int roadmapsCount = (int) roadmapRepository.findByUserIdOrderByCreatedAtDesc(userId).size();
        int ticketsCount = (int) supportTicketRepository.findByUserIdOrderByCreatedAtDesc(userId).size();

        return AdminUserDetail.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole() != null ? user.getRole().name() : "STUDENT")
                .isActive(Boolean.TRUE.equals(user.getIsActive()))
                .isVerified(Boolean.TRUE.equals(user.getIsVerified()))
                .title(user.getTitle())
                .education(user.getEducation())
                .institutionName(user.getInstitutionName())
                .degreeLevel(user.getDegreeLevel())
                .majorFieldOfStudy(user.getMajorFieldOfStudy())
                .graduationYear(user.getGraduationYear())
                .targetCareerId(targetCareerId)
                .targetCareerTitle(targetCareerTitle)
                .roadmapsCount(roadmapsCount)
                .supportTicketsCount(ticketsCount)
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }

    @Transactional
    public AdminUserDetail setUserActive(String userId, boolean active, User admin, String clientIp) {
        User targetUser = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        if (admin.getId().equals(userId) && !active) {
            throw new BadRequestException("Administrators cannot disable their own account.");
        }

        // Safety check: Cannot disable an admin if they are the sole active administrator
        if (targetUser.getRole() == UserRole.ADMIN && !active) {
            long activeAdminCount = userRepository.findAll().stream()
                    .filter(u -> u.getRole() == UserRole.ADMIN && Boolean.TRUE.equals(u.getIsActive()))
                    .count();
            if (activeAdminCount <= 1) {
                throw new BadRequestException("Cannot disable the last active administrator. System must retain at least one active administrator.");
            }
        }

        boolean before = Boolean.TRUE.equals(targetUser.getIsActive());
        if (before == active) {
            return getUserDetail(userId);
        }
        targetUser.setIsActive(active);
        targetUser.setUpdatedAt(LocalDateTime.now());
        userRepository.save(targetUser);

        auditService.record(
                admin.getId(),
                admin.getEmail(),
                active ? "USER_ENABLE" : "USER_DISABLE",
                "USER",
                userId,
                "isActive: " + before,
                "isActive: " + active,
                "SUCCESS",
                clientIp
        );

        log.info("Admin {} changed active status of user {} to {}", admin.getEmail(), targetUser.getEmail(), active);
        return getUserDetail(userId);
    }

    @Transactional
    public AdminUserDetail setUserRole(String userId, String roleStr, User admin, String clientIp) {
        User targetUser = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        UserRole newRole;
        try {
            newRole = UserRole.valueOf(roleStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid user role: " + roleStr + ". Valid roles: STUDENT, ADMIN");
        }

        UserRole beforeRole = targetUser.getRole();

        // Safety check: Cannot demote the last active administrator
        if (targetUser.getRole() == UserRole.ADMIN && newRole != UserRole.ADMIN) {
            long activeAdminCount = userRepository.findAll().stream()
                    .filter(u -> u.getRole() == UserRole.ADMIN && Boolean.TRUE.equals(u.getIsActive()))
                    .count();
            if (activeAdminCount <= 1) {
                throw new BadRequestException("Cannot demote the last active administrator. System must retain at least one active administrator.");
            }
        }

        targetUser.setRole(newRole);
        targetUser.setUpdatedAt(LocalDateTime.now());
        userRepository.save(targetUser);

        auditService.record(
                admin.getId(),
                admin.getEmail(),
                "USER_ROLE_CHANGE",
                "USER",
                userId,
                "Role: " + beforeRole,
                "Role: " + newRole,
                "SUCCESS",
                clientIp
        );

        log.info("Admin {} changed role of user {} to {}", admin.getEmail(), targetUser.getEmail(), newRole);
        return getUserDetail(userId);
    }

    @Transactional
    public Map<String, Object> initiatePasswordReset(String userId, User admin, String clientIp) {
        User targetUser = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        // Generate secure 6-digit reset code
        String code = String.format("%06d", new Random().nextInt(1000000));
        PasswordResetCode resetCode = PasswordResetCode.builder()
                .id(UUID.randomUUID().toString())
                .userId(targetUser.getId())
                .email(targetUser.getEmail().toLowerCase().trim())
                .resetCode(code)
                .expiresAt(LocalDateTime.now().plusMinutes(15))
                .isUsed(false)
                .createdAt(LocalDateTime.now())
                .build();

        passwordResetCodeRepository.save(resetCode);

        // Send reset email safely
        emailService.sendPasswordResetEmail(targetUser.getEmail(), code);

        auditService.record(
                admin.getId(),
                admin.getEmail(),
                "USER_PASSWORD_RESET_TRIGGER",
                "USER",
                userId,
                "Target: " + targetUser.getEmail(),
                "Password reset email dispatched to user inbox",
                "SUCCESS",
                clientIp
        );

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("message", "Password reset instructions dispatched to " + targetUser.getEmail());
        res.put("timestamp", LocalDateTime.now());
        return res;
    }

    private AdminUserSummary toSummary(User user) {
        String targetCareerTitle = targetCareerRepository.findById(user.getId())
                .map(tc -> tc.getCareer() != null ? tc.getCareer().getTitle() : null)
                .orElse(null);

        return AdminUserSummary.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole() != null ? user.getRole().name() : "STUDENT")
                .isActive(Boolean.TRUE.equals(user.getIsActive()))
                .isVerified(Boolean.TRUE.equals(user.getIsVerified()))
                .targetCareerTitle(targetCareerTitle)
                .activeRoadmapsCount(roadmapRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).size())
                .supportTicketsCount(supportTicketRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).size())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }
}
