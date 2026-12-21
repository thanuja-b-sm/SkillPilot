package com.skillpilot.service;

import com.skillpilot.dto.request.LoginRequest;
import com.skillpilot.dto.request.RegisterRequest;
import com.skillpilot.dto.response.AuthResponse;
import com.skillpilot.dto.response.UserProfileResponse;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserRole;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.DuplicateResourceException;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.exception.UnauthorizedException;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.security.JwtTokenProvider;
import com.skillpilot.security.SecurityUser;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class AuthService {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final AuthenticationManager authenticationManager;
    private final UserProfileMapper userProfileMapper;
    private final EmailService emailService;

    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*[0-9])(?=.*[A-Z]).{8,}$");

    private final com.skillpilot.repository.PasswordResetCodeRepository passwordResetCodeRepository;
    private final com.skillpilot.repository.EmailVerificationRepository emailVerificationRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.skillpilot.service.analytics.ProductAnalyticsService analyticsService;
    private static final java.security.SecureRandom SECURE_RANDOM = new java.security.SecureRandom();
    private static final int MAX_RESET_ATTEMPTS = 5;

    @org.springframework.beans.factory.annotation.Autowired
    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider tokenProvider,
            AuthenticationManager authenticationManager,
            UserProfileMapper userProfileMapper,
            @org.springframework.beans.factory.annotation.Autowired(required = false) EmailService emailService,
            com.skillpilot.repository.PasswordResetCodeRepository passwordResetCodeRepository,
            com.skillpilot.repository.EmailVerificationRepository emailVerificationRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.authenticationManager = authenticationManager;
        this.userProfileMapper = userProfileMapper;
        this.emailService = emailService;
        this.passwordResetCodeRepository = passwordResetCodeRepository;
        this.emailVerificationRepository = emailVerificationRepository;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request == null || request.getEmail() == null || request.getPassword() == null) {
            throw new BadRequestException("Registration details cannot be null");
        }

        String email = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Email address is already registered: " + email);
        }

        if (!PASSWORD_PATTERN.matcher(request.getPassword()).matches()) {
            throw new BadRequestException("Password must be at least 8 characters long and contain at least one number and one uppercase letter");
        }

        User user = User.builder()
                .id(UUID.randomUUID().toString())
                .name(request.getName().trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(UserRole.STUDENT) // Hardcoded STUDENT to prevent privilege escalation
                .isVerified(false)
                .experienceYears(0)
                .completionPercentage(0)
                .build();

        // Invalidate previous active verification codes if any
        emailVerificationRepository.invalidateAllActiveCodesForEmail(email);

        User savedUser = userRepository.saveAndFlush(user);

        // Generate 6-digit cryptographically secure verification code
        String verificationCode = String.format("%06d", SECURE_RANDOM.nextInt(1000000));
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(15);
        String verificationId = UUID.randomUUID().toString();

        com.skillpilot.entity.EmailVerification verificationEntity = com.skillpilot.entity.EmailVerification.builder()
                .id(verificationId)
                .userId(savedUser.getId())
                .email(email)
                .verificationCode(verificationCode)
                .expiresAt(expiresAt)
                .attemptsCount(0)
                .isVerified(false)
                .build();

        emailVerificationRepository.save(verificationEntity);
        logger.info("Account email verification code generated and persisted for user: {} [VerificationID: {}, ExpiresAt: {}]", email, verificationId, expiresAt);

        if (emailService != null) {
            logger.info("Dispatching account verification email via EmailService to recipient: {}", email);
            emailService.sendEmailVerificationCode(email, verificationCode, expiresAt);
        } else {
            logger.warn("EmailService is not available; skipping account verification email dispatch for recipient: {}", email);
        }

        if (analyticsService != null) {
            try {
                analyticsService.recordEvent(
                        com.skillpilot.service.analytics.ProductEventTaxonomy.USER_REGISTERED,
                        savedUser.getId(),
                        "BACKEND",
                        "AUTH",
                        "USER",
                        savedUser.getId(),
                        java.util.Map.of("role", savedUser.getRole() != null ? savedUser.getRole().name() : "STUDENT"),
                        "reg_" + savedUser.getId(),
                        null
                );
            } catch (Exception ex) {
                logger.warn("Failed to record USER_REGISTERED analytics event: {}", ex.getMessage());
            }
        }

        return AuthResponse.builder()
                .requiresVerification(true)
                .email(email)
                .message("Account registered successfully. Please enter the 6-digit verification code sent to your email.")
                .build();
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        if (request == null || request.getEmail() == null || request.getPassword() == null) {
            throw new BadRequestException("Email and password are required");
        }

        String email = request.getEmail().trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }

        if (!Boolean.TRUE.equals(user.getIsVerified())) {
            logger.warn("Login rejected for unverified account: {}", email);
            throw new BadRequestException("Account email is not verified. Please verify your email before logging in.");
        }

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.getPassword()));

        String token = tokenProvider.generateToken(authentication);
        UserProfileResponse profileResponse = userProfileMapper.toProfileResponse(user);

        if (analyticsService != null) {
            try {
                analyticsService.recordEvent(
                        com.skillpilot.service.analytics.ProductEventTaxonomy.USER_LOGIN,
                        user.getId(),
                        "BACKEND",
                        "AUTH",
                        "USER",
                        user.getId(),
                        java.util.Map.of("role", user.getRole() != null ? user.getRole().name() : "STUDENT"),
                        null,
                        null
                );
            } catch (Exception ex) {
                logger.warn("Failed to record USER_LOGIN analytics event: {}", ex.getMessage());
            }
        }

        return AuthResponse.builder()
                .token(token)
                .userRole(user.getRole().getValue())
                .userProfile(profileResponse)
                .build();
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentUser(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user profile not found with ID: " + userId));
        return userProfileMapper.toProfileResponse(user);
    }

    @Transactional
    public com.skillpilot.dto.response.ForgotPasswordResponse forgotPassword(com.skillpilot.dto.request.ForgotPasswordRequest request) {
        if (request == null || request.getEmail() == null || request.getEmail().isBlank()) {
            throw new BadRequestException("Email address is required");
        }

        String email = request.getEmail().trim().toLowerCase();
        logger.info("Forgot password request received for email: {}", email);
        java.util.Optional<User> userOpt = userRepository.findByEmailIgnoreCase(email);

        if (userOpt.isPresent()) {
            User user = userOpt.get();
            // Invalidate any existing active unused codes for this email
            passwordResetCodeRepository.invalidateAllActiveCodesForEmail(email);

            // Generate 6-digit cryptographically secure code
            String resetCode = String.format("%06d", SECURE_RANDOM.nextInt(1000000));
            java.time.LocalDateTime expiresAt = java.time.LocalDateTime.now().plusMinutes(15);
            String resetId = UUID.randomUUID().toString();

            com.skillpilot.entity.PasswordResetCode codeEntity = com.skillpilot.entity.PasswordResetCode.builder()
                    .id(resetId)
                    .userId(user.getId())
                    .email(email)
                    .resetCode(resetCode)
                    .expiresAt(expiresAt)
                    .attemptsCount(0)
                    .isUsed(false)
                    .build();

            passwordResetCodeRepository.save(codeEntity);
            logger.info("Password reset code generated and persisted to database for recipient: {} [ResetID: {}, ExpiresAt: {}]", email, resetId, expiresAt);

            if (emailService != null) {
                logger.info("Dispatching password reset verification email via EmailService for recipient: {}", email);
                emailService.sendPasswordResetEmail(email, resetCode, resetId, expiresAt);
            } else {
                logger.warn("EmailService is not available; skipping email dispatch for recipient: {}", email);
            }
        } else {

            logger.info("Forgot password requested for non-existent email (anti-enumeration active): {}", email);
        }

        // Generic response — does not reveal whether the email exists (anti-enumeration)
        return com.skillpilot.dto.response.ForgotPasswordResponse.builder()
                .message("If an account with that email address is registered in SkillPilot, a 6-digit verification code has been sent.")
                .resetCode(null)
                .build();
    }

    @Transactional
    public com.skillpilot.dto.response.ForgotPasswordResponse resetPassword(com.skillpilot.dto.request.ResetPasswordRequest request) {
        if (request == null || request.getEmail() == null || request.getResetCode() == null || request.getNewPassword() == null) {
            throw new BadRequestException("Email, reset code, and new password are required");
        }

        String email = request.getEmail().trim().toLowerCase();
        logger.info("Password reset submission received for email: {}", email);

        com.skillpilot.entity.PasswordResetCode activeCode = passwordResetCodeRepository
                .findFirstByEmailIgnoreCaseAndIsUsedFalseOrderByCreatedAtDesc(email)
                .orElseThrow(() -> {
                    logger.warn("Password reset failed: No active/unused reset code found in database for email: {}", email);
                    return new BadRequestException("Invalid or expired verification reset code. Please request a new code.");
                });

        if (activeCode.getExpiresAt().isBefore(java.time.LocalDateTime.now())) {
            activeCode.setIsUsed(true);
            passwordResetCodeRepository.save(activeCode);
            logger.warn("Password reset failed: Reset code expired for email: {}", email);
            throw new BadRequestException("Verification reset code has expired. Please request a new code.");
        }

        if (activeCode.getAttemptsCount() >= MAX_RESET_ATTEMPTS) {
            activeCode.setIsUsed(true);
            passwordResetCodeRepository.save(activeCode);
            logger.warn("Password reset failed: Max attempts ({}) exceeded for email: {}", MAX_RESET_ATTEMPTS, email);
            throw new BadRequestException("Maximum verification attempts exceeded. Please request a new verification code.");
        }

        if (!activeCode.getResetCode().equals(request.getResetCode().trim())) {
            activeCode.setAttemptsCount(activeCode.getAttemptsCount() + 1);
            if (activeCode.getAttemptsCount() >= MAX_RESET_ATTEMPTS) {
                activeCode.setIsUsed(true);
            }
            passwordResetCodeRepository.save(activeCode);
            logger.warn("Password reset code mismatch for email: {}. Attempt count: {}/{}", email, activeCode.getAttemptsCount(), MAX_RESET_ATTEMPTS);
            if (activeCode.getIsUsed()) {
                throw new BadRequestException("Maximum verification attempts exceeded. Please request a new verification code.");
            }
            throw new BadRequestException("Invalid verification reset code.");
        }

        if (!PASSWORD_PATTERN.matcher(request.getNewPassword()).matches()) {
            throw new BadRequestException("Password must be at least 8 characters long and contain at least one number and one uppercase letter");
        }

        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        // Mark code as used
        activeCode.setIsUsed(true);
        passwordResetCodeRepository.save(activeCode);
        logger.info("Password reset successfully completed in database for email: {}", email);

        return com.skillpilot.dto.response.ForgotPasswordResponse.builder()
                .message("Password updated successfully. You can now log in with your new password.")
                .resetCode(null)
                .build();
    }

    @Transactional
    public AuthResponse verifyEmail(com.skillpilot.dto.request.VerifyEmailRequest request) {
        if (request == null || request.getEmail() == null || request.getVerificationCode() == null) {
            throw new BadRequestException("Email and verification code are required");
        }

        String email = request.getEmail().trim().toLowerCase();
        logger.info("Account email verification attempt received for: {}", email);

        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));

        if (Boolean.TRUE.equals(user.getIsVerified())) {
            SecurityUser securityUser = new SecurityUser(user);
            Authentication authentication = new UsernamePasswordAuthenticationToken(
                    securityUser, null, securityUser.getAuthorities());
            String token = tokenProvider.generateToken(authentication);
            UserProfileResponse profileResponse = userProfileMapper.toProfileResponse(user);
            return AuthResponse.builder()
                    .token(token)
                    .userRole(user.getRole().getValue())
                    .userProfile(profileResponse)
                    .requiresVerification(false)
                    .message("Account is already verified.")
                    .build();
        }

        com.skillpilot.entity.EmailVerification activeCode = emailVerificationRepository
                .findFirstByEmailIgnoreCaseAndIsVerifiedFalseOrderByCreatedAtDesc(email)
                .orElseThrow(() -> {
                    logger.warn("Email verification failed: No active verification code found in database for email: {}", email);
                    return new BadRequestException("Invalid or expired verification code. Please request a new code.");
                });

        if (activeCode.getExpiresAt().isBefore(java.time.LocalDateTime.now())) {
            activeCode.setIsVerified(true);
            emailVerificationRepository.save(activeCode);
            logger.warn("Email verification failed: Verification code expired for email: {}", email);
            throw new BadRequestException("Verification code has expired. Please request a new code.");
        }

        if (activeCode.getAttemptsCount() >= MAX_RESET_ATTEMPTS) {
            activeCode.setIsVerified(true);
            emailVerificationRepository.save(activeCode);
            logger.warn("Email verification failed: Max attempts ({}) exceeded for email: {}", MAX_RESET_ATTEMPTS, email);
            throw new BadRequestException("Maximum verification attempts exceeded. Please request a new verification code.");
        }

        if (!activeCode.getVerificationCode().equals(request.getVerificationCode().trim())) {
            activeCode.setAttemptsCount(activeCode.getAttemptsCount() + 1);
            if (activeCode.getAttemptsCount() >= MAX_RESET_ATTEMPTS) {
                activeCode.setIsVerified(true);
            }
            emailVerificationRepository.save(activeCode);
            logger.warn("Email verification code mismatch for email: {}. Attempt count: {}/{}", email, activeCode.getAttemptsCount(), MAX_RESET_ATTEMPTS);
            if (Boolean.TRUE.equals(activeCode.getIsVerified())) {
                throw new BadRequestException("Maximum verification attempts exceeded. Please request a new verification code.");
            }
            throw new BadRequestException("Invalid verification code.");
        }

        activeCode.setIsVerified(true);
        emailVerificationRepository.save(activeCode);

        user.setIsVerified(true);
        User verifiedUser = userRepository.save(user);
        logger.info("Account email successfully verified for user: {}", email);

        SecurityUser securityUser = new SecurityUser(verifiedUser);
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                securityUser, null, securityUser.getAuthorities());
        String token = tokenProvider.generateToken(authentication);
        UserProfileResponse profileResponse = userProfileMapper.toProfileResponse(verifiedUser);

        return AuthResponse.builder()
                .token(token)
                .userRole(verifiedUser.getRole().getValue())
                .userProfile(profileResponse)
                .requiresVerification(false)
                .message("Account email verified successfully.")
                .build();
    }

    @Transactional
    public AuthResponse resendVerificationCode(com.skillpilot.dto.request.ResendVerificationRequest request) {
        if (request == null || request.getEmail() == null || request.getEmail().isBlank()) {
            throw new BadRequestException("Email address is required");
        }

        String email = request.getEmail().trim().toLowerCase();
        logger.info("Resend verification code requested for email: {}", email);
        java.util.Optional<User> userOpt = userRepository.findByEmailIgnoreCase(email);

        if (userOpt.isPresent()) {
            User user = userOpt.get();
            if (!Boolean.TRUE.equals(user.getIsVerified())) {
                emailVerificationRepository.invalidateAllActiveCodesForEmail(email);

                String verificationCode = String.format("%06d", SECURE_RANDOM.nextInt(1000000));
                LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(15);
                String verificationId = UUID.randomUUID().toString();

                com.skillpilot.entity.EmailVerification verificationEntity = com.skillpilot.entity.EmailVerification.builder()
                        .id(verificationId)
                        .userId(user.getId())
                        .email(email)
                        .verificationCode(verificationCode)
                        .expiresAt(expiresAt)
                        .attemptsCount(0)
                        .isVerified(false)
                        .build();

                emailVerificationRepository.save(verificationEntity);
                logger.info("New verification code persisted for user: {} [VerificationID: {}, ExpiresAt: {}]", email, verificationId, expiresAt);

                if (emailService != null) {
                    logger.info("Dispatching new verification email to recipient: {}", email);
                    emailService.sendEmailVerificationCode(email, verificationCode, expiresAt);
                } else {
                    logger.warn("EmailService is not available; skipping email dispatch for recipient: {}", email);
                }
            } else {
                logger.info("User {} is already verified; no new verification code generated.", email);
            }
        } else {
            logger.info("Resend verification requested for non-existent email (anti-enumeration active): {}", email);
        }

        return AuthResponse.builder()
                .requiresVerification(true)
                .email(email)
                .message("If an unverified account with that email address exists, a new 6-digit verification code has been sent.")
                .build();
    }
}

