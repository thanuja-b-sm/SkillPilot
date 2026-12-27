package com.skillpilot.service;

import com.skillpilot.entity.MatchingConfiguration;
import com.skillpilot.entity.User;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.repository.MatchingConfigurationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class MatchingConfigGovernanceService {

    private final MatchingConfigurationRepository configRepository;
    private final AdminAuditService auditService;

    @Transactional(readOnly = true)
    public MatchingConfiguration getActiveConfiguration() {
        return configRepository.findFirstByStatusOrderByPublishedAtDesc("ACTIVE")
                .orElseGet(() -> MatchingConfiguration.builder()
                        .id("config-v5.0")
                        .version("config-v5.0")
                        .algorithmVersion("Deterministic Algorithm v5.0")
                        .skillWeight(new BigDecimal("0.350"))
                        .interestWeight(new BigDecimal("0.200"))
                        .orientationWeight(new BigDecimal("0.150"))
                        .experienceWeight(new BigDecimal("0.150"))
                        .educationWeight(new BigDecimal("0.150"))
                        .thresholdStrongFit(80)
                        .thresholdGoodFit(65)
                        .thresholdPossibleFit(50)
                        .minEvidenceThreshold(0)
                        .status("ACTIVE")
                        .publishedAt(LocalDateTime.now())
                        .createdAt(LocalDateTime.now())
                        .build());
    }

    @Transactional(readOnly = true)
    public List<MatchingConfiguration> getAllConfigurations() {
        return configRepository.findAllByOrderByPublishedAtDesc();
    }

    @Transactional
    public MatchingConfiguration publishConfiguration(
            BigDecimal skillWeight,
            BigDecimal interestWeight,
            BigDecimal orientationWeight,
            BigDecimal experienceWeight,
            BigDecimal educationWeight,
            Integer thresholdStrongFit,
            Integer thresholdGoodFit,
            Integer thresholdPossibleFit,
            Integer minEvidenceThreshold,
            User admin,
            String clientIp
    ) {
        // 1. Validate weights non-null and non-negative
        if (skillWeight == null || interestWeight == null || orientationWeight == null ||
                experienceWeight == null || educationWeight == null) {
            throw new BadRequestException("All 5 core dimension weights must be specified.");
        }
        if (skillWeight.compareTo(BigDecimal.ZERO) < 0 || interestWeight.compareTo(BigDecimal.ZERO) < 0 ||
                orientationWeight.compareTo(BigDecimal.ZERO) < 0 || experienceWeight.compareTo(BigDecimal.ZERO) < 0 ||
                educationWeight.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Weights must be non-negative.");
        }

        // 2. Validate weight sum == 1.0 (with 0.001 tolerance)
        BigDecimal sum = skillWeight.add(interestWeight).add(orientationWeight).add(experienceWeight).add(educationWeight);
        if (sum.subtract(BigDecimal.ONE).abs().compareTo(new BigDecimal("0.001")) > 0) {
            throw new BadRequestException("Weights must sum exactly to 1.0 (100%). Current sum: " + sum);
        }

        // 3. Validate thresholds
        if (thresholdStrongFit == null || thresholdGoodFit == null || thresholdPossibleFit == null) {
            throw new BadRequestException("Fit score thresholds must be provided.");
        }
        if (thresholdPossibleFit < 0 || thresholdPossibleFit >= thresholdGoodFit ||
                thresholdGoodFit >= thresholdStrongFit || thresholdStrongFit > 100) {
            throw new BadRequestException(String.format(
                    "Thresholds must satisfy: 0 <= Possible (%d) < Good (%d) < Strong (%d) <= 100",
                    thresholdPossibleFit, thresholdGoodFit, thresholdStrongFit
            ));
        }

        int minEvidence = (minEvidenceThreshold != null && minEvidenceThreshold >= 0) ? minEvidenceThreshold : 0;

        // 4. Supersede current active configurations
        MatchingConfiguration currentActive = configRepository.findFirstByStatusOrderByPublishedAtDesc("ACTIVE").orElse(null);
        String beforeSummary = currentActive != null
                ? String.format("Version: %s, Skill: %s, Interest: %s, Orient: %s, Exp: %s, Edu: %s, Thresholds: [%d/%d/%d]",
                currentActive.getVersion(), currentActive.getSkillWeight(), currentActive.getInterestWeight(),
                currentActive.getOrientationWeight(), currentActive.getExperienceWeight(), currentActive.getEducationWeight(),
                currentActive.getThresholdStrongFit(), currentActive.getThresholdGoodFit(), currentActive.getThresholdPossibleFit())
                : "None";

        List<MatchingConfiguration> activeConfigs = configRepository.findAll().stream()
                .filter(c -> "ACTIVE".equalsIgnoreCase(c.getStatus()))
                .toList();
        for (MatchingConfiguration c : activeConfigs) {
            c.setStatus("SUPERSEDED");
            configRepository.save(c);
        }

        // 5. Create new version
        long configCount = configRepository.count() + 1;
        String newVersion = "config-v5." + configCount;

        MatchingConfiguration newConfig = MatchingConfiguration.builder()
                .id(UUID.randomUUID().toString())
                .version(newVersion)
                .algorithmVersion("Deterministic Algorithm v5.0")
                .skillWeight(skillWeight)
                .interestWeight(interestWeight)
                .orientationWeight(orientationWeight)
                .experienceWeight(experienceWeight)
                .educationWeight(educationWeight)
                .thresholdStrongFit(thresholdStrongFit)
                .thresholdGoodFit(thresholdGoodFit)
                .thresholdPossibleFit(thresholdPossibleFit)
                .minEvidenceThreshold(minEvidence)
                .status("ACTIVE")
                .publishedAt(LocalDateTime.now())
                .build();

        MatchingConfiguration saved = configRepository.save(newConfig);

        String afterSummary = String.format("Version: %s, Skill: %s, Interest: %s, Orient: %s, Exp: %s, Edu: %s, Thresholds: [%d/%d/%d]",
                saved.getVersion(), saved.getSkillWeight(), saved.getInterestWeight(),
                saved.getOrientationWeight(), saved.getExperienceWeight(), saved.getEducationWeight(),
                saved.getThresholdStrongFit(), saved.getThresholdGoodFit(), saved.getThresholdPossibleFit());

        // 6. Record audit
        auditService.record(
                admin != null ? admin.getId() : "system",
                admin != null ? admin.getEmail() : "admin@skillpilot.io",
                "CONFIG_PUBLISH",
                "CONFIG",
                saved.getId(),
                beforeSummary,
                afterSummary,
                "SUCCESS",
                clientIp
        );

        log.info("Published new matching intelligence configuration: version={}", newVersion);
        return saved;
    }
}
