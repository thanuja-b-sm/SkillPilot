package com.skillpilot.controller;

import com.skillpilot.dto.request.UserRoleUpdateRequest;
import com.skillpilot.dto.request.UserStatusUpdateRequest;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.AdminUserManagementService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserManagementService userService;

    @GetMapping
    public ResponseEntity<Page<AdminUserManagementService.AdminUserSummary>> searchUsers(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return ResponseEntity.ok(userService.searchUsers(query, role, isActive, pageable));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<AdminUserManagementService.AdminUserDetail> getUserDetail(@PathVariable String userId) {
        return ResponseEntity.ok(userService.getUserDetail(userId));
    }

    @PutMapping("/{userId}/status")
    public ResponseEntity<AdminUserManagementService.AdminUserDetail> updateUserStatus(
            @PathVariable String userId,
            @Valid @RequestBody UserStatusUpdateRequest req,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(userService.setUserActive(
                userId,
                req.getIsActive(),
                user != null ? user.getUser() : null,
                request.getRemoteAddr()
        ));
    }

    @PutMapping("/{userId}/role")
    public ResponseEntity<AdminUserManagementService.AdminUserDetail> updateUserRole(
            @PathVariable String userId,
            @Valid @RequestBody UserRoleUpdateRequest req,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(userService.setUserRole(
                userId,
                req.getRole(),
                user != null ? user.getUser() : null,
                request.getRemoteAddr()
        ));
    }

    @PostMapping("/{userId}/reset-password")
    public ResponseEntity<Map<String, Object>> initiatePasswordReset(
            @PathVariable String userId,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        return ResponseEntity.ok(userService.initiatePasswordReset(
                userId,
                user != null ? user.getUser() : null,
                request.getRemoteAddr()
        ));
    }
}
