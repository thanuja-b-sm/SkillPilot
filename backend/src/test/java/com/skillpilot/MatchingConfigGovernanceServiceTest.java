package com.skillpilot;

import com.skillpilot.entity.MatchingConfiguration;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserRole;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.repository.MatchingConfigurationRepository;
import com.skillpilot.service.AdminAuditService;
import com.skillpilot.service.MatchingConfigGovernanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchingConfigGovernanceServiceTest {

    @Mock
    private MatchingConfigurationRepository configRepository;

    @Mock
    private AdminAuditService auditService;

    private MatchingConfigGovernanceService governanceService;

    private User admin;

    @BeforeEach
    void setUp() {
        governanceService = new MatchingConfigGovernanceService(configRepository, auditService);
        admin = User.builder()
                .id("admin-1")
                .email("admin@skillpilot.io")
                .role(UserRole.ADMIN)
                .build();
    }

    @Test
    @DisplayName("Should successfully publish valid configuration and supersede previous")
    void testPublishValidConfiguration() {
        MatchingConfiguration existing = MatchingConfiguration.builder()
                .id("config-v5.0")
                .version("config-v5.0")
                .status("ACTIVE")
                .skillWeight(new BigDecimal("0.350"))
                .interestWeight(new BigDecimal("0.200"))
                .orientationWeight(new BigDecimal("0.150"))
                .experienceWeight(new BigDecimal("0.150"))
                .educationWeight(new BigDecimal("0.150"))
                .thresholdStrongFit(80)
                .thresholdGoodFit(65)
                .thresholdPossibleFit(50)
                .publishedAt(LocalDateTime.now())
                .build();

        when(configRepository.findFirstByStatusOrderByPublishedAtDesc("ACTIVE")).thenReturn(Optional.of(existing));
        when(configRepository.findAll()).thenReturn(List.of(existing));
        when(configRepository.count()).thenReturn(1L);
        when(configRepository.save(any(MatchingConfiguration.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MatchingConfiguration result = governanceService.publishConfiguration(
                new BigDecimal("0.400"),
                new BigDecimal("0.200"),
                new BigDecimal("0.150"),
                new BigDecimal("0.150"),
                new BigDecimal("0.100"),
                85, 70, 55, 0,
                admin, "127.0.0.1"
        );

        assertNotNull(result);
        assertEquals("config-v5.2", result.getVersion());
        assertEquals(new BigDecimal("0.400"), result.getSkillWeight());
        assertEquals("ACTIVE", result.getStatus());
        assertEquals("SUPERSEDED", existing.getStatus());

        verify(auditService, times(1)).record(
                eq("admin-1"), eq("admin@skillpilot.io"), eq("CONFIG_PUBLISH"),
                eq("CONFIG"), anyString(), anyString(), anyString(), eq("SUCCESS"), eq("127.0.0.1")
        );
    }

    @Test
    @DisplayName("Should reject publication when weights do not sum to 1.0")
    void testRejectInvalidWeightSum() {
        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                governanceService.publishConfiguration(
                        new BigDecimal("0.500"),
                        new BigDecimal("0.300"),
                        new BigDecimal("0.150"),
                        new BigDecimal("0.150"),
                        new BigDecimal("0.150"), // sum = 1.25
                        80, 65, 50, 0,
                        admin, "127.0.0.1"
                )
        );

        assertTrue(ex.getMessage().contains("Weights must sum exactly to 1.0"));
        verifyNoInteractions(auditService);
    }

    @Test
    @DisplayName("Should reject negative weights")
    void testRejectNegativeWeights() {
        assertThrows(BadRequestException.class, () ->
                governanceService.publishConfiguration(
                        new BigDecimal("-0.100"),
                        new BigDecimal("0.400"),
                        new BigDecimal("0.250"),
                        new BigDecimal("0.250"),
                        new BigDecimal("0.200"),
                        80, 65, 50, 0,
                        admin, "127.0.0.1"
                )
        );
    }

    @Test
    @DisplayName("Should reject disordered thresholds (good >= strong)")
    void testRejectDisorderedThresholds() {
        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                governanceService.publishConfiguration(
                        new BigDecimal("0.350"),
                        new BigDecimal("0.200"),
                        new BigDecimal("0.150"),
                        new BigDecimal("0.150"),
                        new BigDecimal("0.150"),
                        70, 75, 50, 0, // Strong 70 < Good 75!
                        admin, "127.0.0.1"
                )
        );

        assertTrue(ex.getMessage().contains("Thresholds must satisfy"));
    }
}
