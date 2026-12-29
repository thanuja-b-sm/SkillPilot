package com.skillpilot.controller.v2;

import com.skillpilot.dto.v2.Phase3Dtos.*;
import com.skillpilot.entity.assessment.*;
import com.skillpilot.repository.assessment.PgAssessmentOptionRepository;
import com.skillpilot.repository.assessment.PgAssessmentResponseRepository;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.assessment.ProgressiveAssessmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/v2/assessment")
@RequiredArgsConstructor
public class ProgressiveAssessmentController {

    private final ProgressiveAssessmentService assessmentService;
    private final PgAssessmentOptionRepository optionRepo;
    private final PgAssessmentResponseRepository responseRepo;

    @GetMapping("/versions/current")
    public ResponseEntity<VersionStatusDto> getCurrentVersion(@AuthenticationPrincipal SecurityUser user) {
        var vs = assessmentService.getCurrentVersionStatus(user.getId());
        var v = vs.version();
        return ResponseEntity.ok(new VersionStatusDto(
                v.getId(), v.getVersionCode(), v.getTitle(), v.getInstrumentStatus(),
                Boolean.TRUE.equals(v.getIsExploratory()), v.getDisclaimerText(),
                vs.hasConsented(), vs.consentAt(), v.getPublishedAt()));
    }

    @PostMapping("/consent")
    public ResponseEntity<ConsentResponseDto> recordConsent(@AuthenticationPrincipal SecurityUser user) {
        LocalDateTime at = assessmentService.recordConsent(user.getId());
        return ResponseEntity.ok(new ConsentResponseDto(true, at));
    }

    @PostMapping("/sessions")
    @Transactional
    public ResponseEntity<SessionDetailDto> startOrResumeSession(
            @AuthenticationPrincipal SecurityUser user,
            @Valid @RequestBody StartSessionRequest req) {
        var result = assessmentService.startOrResumeSession(
                user.getId(), req.level(), req.parentSessionId(), req.idempotencyKey());
        SessionDetailDto dto = toDetailDto(result.session(), result.resumedOrIdempotent());
        return ResponseEntity.status(result.resumedOrIdempotent() ? HttpStatus.OK : HttpStatus.CREATED).body(dto);
    }

    @GetMapping("/sessions")
    @Transactional(readOnly = true)
    public ResponseEntity<List<SessionSummaryDto>> listSessions(@AuthenticationPrincipal SecurityUser user) {
        return ResponseEntity.ok(assessmentService.listSessions(user.getId()).stream()
                .map(SessionSummaryDto::from).toList());
    }

    @GetMapping("/sessions/{sessionId}")
    @Transactional(readOnly = true)
    public ResponseEntity<SessionDetailDto> getSession(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String sessionId) {
        PgAssessmentSession session = assessmentService.getOwnedSession(user.getId(), sessionId);
        return ResponseEntity.ok(toDetailDto(session, false));
    }

    @PutMapping("/sessions/{sessionId}/responses/{itemId}")
    public ResponseEntity<ResponseSavedDto> saveResponse(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String sessionId,
            @PathVariable String itemId,
            @Valid @RequestBody SaveResponseRequest req) {
        PgAssessmentResponse saved = assessmentService.saveResponse(user.getId(), sessionId, itemId, req.optionId());
        PgAssessmentSession s = assessmentService.getOwnedSession(user.getId(), sessionId);
        return ResponseEntity.ok(new ResponseSavedDto(
                saved.getId(), sessionId, itemId, saved.getOption().getId(),
                saved.getNumericValue(), s.getAnsweredCount(), s.getTotalAssignedCount(), saved.getUpdatedAt()));
    }

    @PostMapping("/sessions/{sessionId}/complete")
    public ResponseEntity<CompleteSessionResponseDto> completeSession(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String sessionId) {
        var res = assessmentService.completeSession(user.getId(), sessionId);
        InterestProfileDto profileDto = toProfileDto(res.profile(), Level2RecommendationDto.from(res.level2Recommendation()));
        return ResponseEntity.ok(new CompleteSessionResponseDto(SessionSummaryDto.from(res.session()), profileDto));
    }

    @GetMapping("/profile/current")
    @Transactional(readOnly = true)
    public ResponseEntity<InterestProfileDto> getCurrentProfile(@AuthenticationPrincipal SecurityUser user) {
        StudentInterestProfile profile = assessmentService.getCurrentProfile(user.getId());
        Level2RecommendationDto rec = profile.getSession().getLevel() == AssessmentEnums.AssessmentLevel.LEVEL_1
                ? Level2RecommendationDto.from(assessmentService.evaluateLevel2Recommendation(profile))
                : new Level2RecommendationDto(false, 0, List.of());
        return ResponseEntity.ok(toProfileDto(profile, rec));
    }

    private SessionDetailDto toDetailDto(PgAssessmentSession session, boolean resumed) {
        List<PgAssessmentItem> items = assessmentService.getAssignedItems(session);
        List<String> itemIds = items.stream().map(PgAssessmentItem::getId).toList();
        Map<String, List<OptionDto>> optionsByItem = new HashMap<>();
        if (!itemIds.isEmpty()) {
            optionRepo.findByItemIdInOrderByItemIdAscDisplayOrderAsc(itemIds)
                    .forEach(o -> optionsByItem
                            .computeIfAbsent(o.getItem().getId(), k -> new ArrayList<>())
                            .add(OptionDto.from(o)));
        }
        List<ItemDto> itemDtos = items.stream().map(i -> new ItemDto(
                i.getId(), i.getItemCode(), i.getLevel(), i.getConstructDomain(),
                i.getDimensionCode(), i.getPromptText(), i.getResponseFormat(),
                optionsByItem.getOrDefault(i.getId(), List.of()))).toList();

        Map<String, String> responses = new LinkedHashMap<>();
        for (PgAssessmentResponse r : responseRepo.findBySessionIdOrderByAnsweredAtAsc(session.getId())) {
            responses.put(r.getItem().getId(), r.getOption().getId());
        }

        return new SessionDetailDto(
                session.getId(),
                session.getVersion().getVersionCode(),
                session.getLevel(),
                session.getParentSession() != null ? session.getParentSession().getId() : null,
                session.getStatus(),
                Boolean.TRUE.equals(session.getVersion().getIsExploratory()),
                session.getVersion().getDisclaimerText(),
                session.getAnsweredCount(),
                session.getTotalAssignedCount(),
                resumed,
                assessmentService.readStringList(session.getTriggeredRuleCodesJson()),
                itemDtos,
                responses
        );
    }

    private InterestProfileDto toProfileDto(StudentInterestProfile p, Level2RecommendationDto rec) {
        return new InterestProfileDto(
                p.getId(),
                p.getSession().getId(),
                p.getVersion().getVersionCode(),
                Boolean.TRUE.equals(p.getIsExploratory()),
                Boolean.TRUE.equals(p.getIsCurrent()),
                ProgressiveAssessmentService.extractRiasecMap(p),
                assessmentService.readCoverageMap(p.getDimensionCoverageJson()),
                assessmentService.readWorkValues(p.getWorkValuesJson()),
                p.getOverallCoveragePct(),
                rec,
                com.skillpilot.dto.v2.Phase3Dtos.EXPLORATORY_NOTICE,
                p.getCreatedAt()
        );
    }
}
