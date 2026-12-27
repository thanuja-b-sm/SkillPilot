package com.skillpilot.testing;

import com.skillpilot.entity.User;
import com.skillpilot.entity.UserRole;
import com.skillpilot.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.UUID;

/**
 * Seeds deterministic E2E test accounts ONLY under the explicit 'e2e' profile
 * after passing SafeTestEnvironmentGuard schema allowlist verification.
 */
@Component
@Profile("e2e")
@RequiredArgsConstructor
@Slf4j
public class TestFixtureBootstrap implements ApplicationRunner {

    public static final String STUDENT_EMAIL = "student.e2e@skillpilot.test";
    public static final String STUDENT_PASSWORD = "E2eStudent!2026";
    public static final String STUDENT_B_EMAIL = "student.b.e2e@skillpilot.test";
    public static final String ADMIN_EMAIL = "admin.e2e@skillpilot.test";
    public static final String ADMIN_PASSWORD = "E2eAdmin!2026";

    private final DataSource dataSource;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${skillpilot.testing.allow-reset:false}")
    private boolean allowReset;

    @Value("${skillpilot.testing.seed-accounts:false}")
    private boolean seedAccounts;

    @Value("${skillpilot.testing.allowed-databases:skillpilot_e2e,skillpilot_test}")
    private String allowedDatabases;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!seedAccounts) {
            return;
        }
        String schemaName;
        try (Connection connection = dataSource.getConnection()) {
            schemaName = connection.getCatalog() != null ? connection.getCatalog() : connection.getSchema();
        }
        SafeTestEnvironmentGuard.assertSafeTestDatabase(schemaName, allowedDatabases, allowReset);

        ensureAccount(STUDENT_EMAIL, "E2E Student", STUDENT_PASSWORD, UserRole.STUDENT);
        ensureAccount(STUDENT_B_EMAIL, "E2E Student B", STUDENT_PASSWORD, UserRole.STUDENT);
        ensureAccount(ADMIN_EMAIL, "E2E Administrator", ADMIN_PASSWORD, UserRole.ADMIN);
        log.info("E2E test accounts verified in isolated schema [{}]. (DEVELOPMENT_FIXTURE)", schemaName);
    }

    private void ensureAccount(String email, String name, String rawPassword, UserRole role) {
        if (userRepository.existsByEmail(email)) {
            return;
        }
        User user = User.builder()
                .id(UUID.randomUUID().toString())
                .name(name)
                .email(email)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .role(role)
                .isActive(true)
                .isVerified(true)
                .build();
        userRepository.save(user);
    }
}
