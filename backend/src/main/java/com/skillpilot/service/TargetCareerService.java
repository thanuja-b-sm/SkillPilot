package com.skillpilot.service;

import com.skillpilot.dto.response.TargetCareerHistoryResponse;
import com.skillpilot.dto.response.TargetCareerResponse;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserTargetCareer;
import com.skillpilot.entity.UserTargetCareerHistory;
import com.skillpilot.entity.guidance.Phase4GuidanceEvaluation;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.ForbiddenException;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.repository.UserTargetCareerHistoryRepository;
import com.skillpilot.repository.UserTargetCareerRepository;
import com.skillpilot.repository.guidance.Phase4GuidanceEvaluationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TargetCareerService {

    public static final String SOURCE_GUIDANCE_V2 = "GUIDANCE_V2";
    public static final String SOURCE_MANUAL_CATALOGUE = "MANUAL_CATALOGUE";
    private static final Set<String> ALLOWED_SOURCES = Set.of(SOURCE_GUIDANCE_V2, SOURCE_MANUAL_CATALOGUE);

    private final UserTargetCareerRepository userTargetCareerRepository;
    private final UserTargetCareerHistoryRepository historyRepository;
    private final UserRepository userRepository;
    private final CareerRepository careerRepository;
    private final Phase4GuidanceEvaluationRepository evaluationRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.skillpilot.service.analytics.ProductAnalyticsService analyticsService;

    @Transactional
    public TargetCareerResponse setTargetCareer(String userId, String careerId) {
        return setTargetCareer(userId, careerId, null, null);
    }

    @Transactional
    public TargetCareerResponse setTargetCareer(String userId, String careerId, String selectionSource, String sourceEvaluationId) {
        User user = userRepository.findByIdWithLock(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        Career career = careerRepository.findById(careerId)
                .orElseThrow(() -> new ResourceNotFoundException("Career", "id", careerId));

        if (!Boolean.TRUE.equals(career.getIsActive())) {
            throw new BadRequestException("Selected career is inactive and cannot be chosen as a target career.");
        }

        String normalizedEvalId = trimToNull(sourceEvaluationId);
        String normalizedSource = trimToNull(selectionSource);
        if (normalizedSource == null) {
            normalizedSource = normalizedEvalId != null ? SOURCE_GUIDANCE_V2 : SOURCE_MANUAL_CATALOGUE;
        } else {
            normalizedSource = normalizedSource.toUpperCase();
        }
        if (!ALLOWED_SOURCES.contains(normalizedSource)) {
            throw new BadRequestException("Invalid selectionSource. Allowed values: GUIDANCE_V2, MANUAL_CATALOGUE.");
        }

        if (normalizedEvalId != null) {
            Phase4GuidanceEvaluation eval = evaluationRepository.findById(normalizedEvalId)
                    .orElseThrow(() -> new ResourceNotFoundException("GuidanceEvaluation", "id", normalizedEvalId));
            if (eval.getUser() == null || !userId.equals(eval.getUser().getId())) {
                throw new ForbiddenException("Source guidance evaluation does not belong to the authenticated user.");
            }
            if (eval.getCareer() == null || !careerId.equals(eval.getCareer().getId())) {
                throw new BadRequestException("Source guidance evaluation does not match the selected career.");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        UserTargetCareer targetCareer = userTargetCareerRepository.findByUserId(userId).orElse(null);

        if (targetCareer != null) {
            boolean careerChanged = !targetCareer.getCareer().getId().equals(career.getId());
            boolean evalChanged = (targetCareer.getSourceEvaluationId() == null && normalizedEvalId != null)
                    || (targetCareer.getSourceEvaluationId() != null && !targetCareer.getSourceEvaluationId().equals(normalizedEvalId));
            if (careerChanged || evalChanged) {
                historyRepository.save(UserTargetCareerHistory.builder()
                        .id(UUID.randomUUID().toString())
                        .user(user)
                        .career(targetCareer.getCareer())
                        .selectionSource(targetCareer.getSelectionSource() != null ? targetCareer.getSelectionSource() : SOURCE_MANUAL_CATALOGUE)
                        .sourceEvaluationId(targetCareer.getSourceEvaluationId())
                        .selectedAt(targetCareer.getSelectedAt() != null ? targetCareer.getSelectedAt() : now)
                        .replacedAt(now)
                        .build());
            }
            targetCareer.setCareer(career);
            targetCareer.setSelectionSource(normalizedSource);
            targetCareer.setSourceEvaluationId(normalizedEvalId);
            targetCareer.setUpdatedAt(now);
        } else {
            targetCareer = UserTargetCareer.builder()
                    .id(UUID.randomUUID().toString())
                    .user(user)
                    .career(career)
                    .selectionSource(normalizedSource)
                    .sourceEvaluationId(normalizedEvalId)
                    .selectedAt(now)
                    .updatedAt(now)
                    .build();
        }

        UserTargetCareer saved = userTargetCareerRepository.saveAndFlush(targetCareer);

        if (analyticsService != null) {
            try {
                analyticsService.recordEvent(
                        com.skillpilot.service.analytics.ProductEventTaxonomy.CAREER_TARGETED,
                        userId,
                        "BACKEND",
                        "CAREERS",
                        "CAREER",
                        career.getId(),
                        java.util.Map.of("careerTitle", career.getTitle(), "selectionSource", normalizedSource),
                        null,
                        null
                );
            } catch (Exception ex) {
                // Analytics logging failure should never abort the business mutation
            }
        }

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public TargetCareerResponse getTargetCareer(String userId) {
        UserTargetCareer targetCareer = userTargetCareerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("TargetCareer", "userId", userId));
        return toResponse(targetCareer);
    }

    @Transactional(readOnly = true)
    public List<TargetCareerHistoryResponse> getTargetHistory(String userId) {
        return historyRepository.findByUserIdOrderBySelectedAtDesc(userId).stream()
                .map(h -> TargetCareerHistoryResponse.builder()
                        .id(h.getId())
                        .careerId(h.getCareer().getId())
                        .careerName(h.getCareer().getTitle())
                        .selectionSource(h.getSelectionSource())
                        .sourceEvaluationId(h.getSourceEvaluationId())
                        .selectedAt(h.getSelectedAt())
                        .replacedAt(h.getReplacedAt())
                        .build())
                .toList();
    }

    private TargetCareerResponse toResponse(UserTargetCareer targetCareer) {
        return TargetCareerResponse.builder()
                .careerId(targetCareer.getCareer().getId())
                .careerName(targetCareer.getCareer().getTitle())
                .selectionSource(targetCareer.getSelectionSource())
                .sourceEvaluationId(targetCareer.getSourceEvaluationId())
                .selectedAt(targetCareer.getSelectedAt())
                .updatedAt(targetCareer.getUpdatedAt())
                .active(targetCareer.getCareer().getIsActive())
                .build();
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
