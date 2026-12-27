package com.skillpilot;

import com.skillpilot.exception.*;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

class ErrorContractAndSecurityTest {

    private GlobalExceptionHandler exceptionHandler;
    private HttpServletRequest request;

    @BeforeEach
    void setUp() {
        exceptionHandler = new GlobalExceptionHandler();
        request = Mockito.mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/test-endpoint");
    }

    @Test
    @DisplayName("404 ResourceNotFoundException returns standard ErrorResponse contract")
    void testResourceNotFoundExceptionContract() {
        ResourceNotFoundException ex = new ResourceNotFoundException("Career", "id", "cloud-architect");
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleResourceNotFound(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(404);
        assertThat(response.getBody().getCode()).isEqualTo("RESOURCE_NOT_FOUND");
        assertThat(response.getBody().getPath()).isEqualTo("/api/test-endpoint");
        assertThat(response.getBody().getMessage()).contains("Career not found with id: 'cloud-architect'");
        assertThat(response.getBody().getTimestamp()).isNotNull();
    }

    @Test
    @DisplayName("400 BadRequestException returns standard ErrorResponse contract")
    void testBadRequestExceptionContract() {
        BadRequestException ex = new BadRequestException("Weekly learning capacity must be between 2 and 60 hours.");
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleBadRequest(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
        assertThat(response.getBody().getCode()).isEqualTo("BAD_REQUEST");
        assertThat(response.getBody().getPath()).isEqualTo("/api/test-endpoint");
        assertThat(response.getBody().getMessage()).contains("Weekly learning capacity must be between 2 and 60 hours.");
    }

    @Test
    @DisplayName("400 Validation error returns standard ErrorResponse with field details")
    void testValidationErrorContract() {
        MethodArgumentNotValidException ex = Mockito.mock(MethodArgumentNotValidException.class);
        BindingResult bindingResult = Mockito.mock(BindingResult.class);
        FieldError fieldError = new FieldError("userDto", "email", "Must be a valid email address");

        when(ex.getBindingResult()).thenReturn(bindingResult);
        when(bindingResult.getFieldErrors()).thenReturn(List.of(fieldError));

        ResponseEntity<ErrorResponse> response = exceptionHandler.handleValidationErrors(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
        assertThat(response.getBody().getCode()).isEqualTo("VALIDATION_ERROR");
        assertThat(response.getBody().getDetails()).containsExactly("email: Must be a valid email address");
    }

    @Test
    @DisplayName("401 UnauthorizedException returns standard ErrorResponse contract")
    void testUnauthorizedExceptionContract() {
        UnauthorizedException ex = new UnauthorizedException("Invalid credentials provided");
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleUnauthorized(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(401);
        assertThat(response.getBody().getCode()).isEqualTo("UNAUTHORIZED");
        assertThat(response.getBody().getMessage()).isEqualTo("Invalid credentials provided");
    }

    @Test
    @DisplayName("401 AuthenticationException returns standard ErrorResponse contract")
    void testAuthenticationExceptionContract() {
        AuthenticationException ex = new AuthenticationException("Bad credentials") {};
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleAuthenticationException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(401);
        assertThat(response.getBody().getCode()).isEqualTo("UNAUTHORIZED");
        assertThat(response.getBody().getMessage()).contains("Authentication failed: Bad credentials");
    }

    @Test
    @DisplayName("403 ForbiddenException returns standard ErrorResponse contract")
    void testForbiddenExceptionContract() {
        ForbiddenException ex = new ForbiddenException("You are not authorized to modify this task.");
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleForbidden(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(403);
        assertThat(response.getBody().getCode()).isEqualTo("FORBIDDEN");
        assertThat(response.getBody().getMessage()).isEqualTo("You are not authorized to modify this task.");
    }

    @Test
    @DisplayName("403 AccessDeniedException returns standard ErrorResponse contract")
    void testAccessDeniedExceptionContract() {
        AccessDeniedException ex = new AccessDeniedException("Access is denied");
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleAccessDeniedException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(403);
        assertThat(response.getBody().getCode()).isEqualTo("ACCESS_DENIED");
        assertThat(response.getBody().getMessage()).contains("Access denied");
    }

    @Test
    @DisplayName("409 DuplicateResourceException returns standard ErrorResponse contract")
    void testDuplicateResourceExceptionContract() {
        DuplicateResourceException ex = new DuplicateResourceException("Email address already registered");
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleDuplicateResource(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(409);
        assertThat(response.getBody().getCode()).isEqualTo("DUPLICATE_RESOURCE");
    }

    @Test
    @DisplayName("409 DataIntegrityViolationException returns standard ErrorResponse contract")
    void testDataIntegrityViolationContract() {
        DataIntegrityViolationException ex = new DataIntegrityViolationException("Duplicate entry 'user-1' for key 'PRIMARY'");
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleDataIntegrityViolation(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(409);
        assertThat(response.getBody().getCode()).isEqualTo("DATA_INTEGRITY_VIOLATION");
        assertThat(response.getBody().getMessage()).contains("Operation could not be completed due to a database constraint");
    }

    @Test
    @DisplayName("500 Unhandled Exception does NOT leak SQL or stacktrace details to client")
    void testUnhandledServerExceptionSanitization() {
        Exception ex = new RuntimeException("SELECT * FROM passwords WHERE secret = '123' FAILED at com.mysql.jdbc...");
        ResponseEntity<ErrorResponse> response = exceptionHandler.handleGlobalException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(500);
        assertThat(response.getBody().getCode()).isEqualTo("INTERNAL_SERVER_ERROR");
        // Must NEVER expose the sensitive message
        assertThat(response.getBody().getMessage()).isEqualTo("An unexpected internal error occurred. Please try again later.");
        assertThat(response.getBody().getDetails()).isNull();
    }
}
