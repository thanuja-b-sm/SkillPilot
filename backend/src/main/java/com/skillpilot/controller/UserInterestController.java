package com.skillpilot.controller;

import com.skillpilot.dto.request.UserInterestsUpdateRequest;
import com.skillpilot.dto.response.UserInterestsResponse;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.UserInterestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user/interests")
@RequiredArgsConstructor
public class UserInterestController {

    private final UserInterestService userInterestService;

    @GetMapping
    public ResponseEntity<UserInterestsResponse> getUserInterests(
            @AuthenticationPrincipal SecurityUser securityUser) {
        if (securityUser == null) {
            throw new com.skillpilot.exception.UnauthorizedException("Full authentication is required to access this resource");
        }
        return ResponseEntity.ok(userInterestService.getUserInterests(securityUser.getId()));
    }

    @PutMapping
    public ResponseEntity<UserInterestsResponse> updateUserInterests(
            @AuthenticationPrincipal SecurityUser securityUser,
            @Valid @RequestBody UserInterestsUpdateRequest request) {
        if (securityUser == null) {
            throw new com.skillpilot.exception.UnauthorizedException("Full authentication is required to access this resource");
        }
        return ResponseEntity.ok(userInterestService.updateUserInterests(securityUser.getId(), request));
    }
}
