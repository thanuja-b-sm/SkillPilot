package com.skillpilot.service.assessment;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.User;
import com.skillpilot.entity.assessment.*;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.repository.assessment.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Phase 3 Stage 3.B: Progressive Assessment lifecycle, deterministic scoring,
 * resumable sessions, consent gating, and immutable profile history.
 *
 * Strictly preserves:
 * - Zero writes to legacy user_question_answers or user_skills (V5 isolated).
 * - NULL for dimensions with < 2/3 Level 1 responses (never coerced to 0).
 * - Equal item weighting across Level 1 + assigned Level 2 on 0-100 normalized scale.
 * - Completed Level 1 profile stays is_current=true if Level 2 is declined/abandoned.
 */
@Service
@RequiredArgsConstructor
public class ProgressiveAssessmentService {

    public static final int MIN_L1_ITEMS_FOR_ELIGIBILITY = 2;
    public static final int EXPECTED_L1_ITEMS_PER_DIM = 3;

    private final PgAssessmentVersionRepository versionRepo;
    private final PgAssessmentItemRepository itemRepo;
    private final PgAssessmentOptionRepository optionRepo;
    private final PgAdaptiveRuleRepository ruleRepo;
    private final PgAssessmentSessionRepository sessionRepo;
    private final PgAssessmentResponseRepository responseRepo;
    private final StudentInterestProfileRepository profileRepo;
    private final UserRepository userRepo;
    private final AdaptiveBranchingEngine branchingEngine;
    private final ObjectMapper objectMapper;

    @PersistenceContext
    private EntityManager entityManager;

    public record DimensionCoverage(
            int l1Expected,
            int l1Answered,
            int l2Assigned,
            int l2Answered,
            int totalAssigned,
            int totalAnswered,
            double coveragePct
    ) {}

    public record VersionStatus(PgAssessmentVersion version, boolean hasConsented, LocalDateTime consentAt) {}
    public record SessionStartResult(PgAssessmentSession session, boolean resumedOrIdempotent) {}
    public record CompletionResult(
            PgAssessmentSession session,
            StudentInterestProfile profile,
            AdaptiveBranchingEngine.BranchingResult level2Recommendation
    ) {}

    @Transactional(readOnly = true)
    public VersionStatus getCurrentVersionStatus(String userId) {
        PgAssessmentVersion version = requirePublishedVersion();
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        return new VersionStatus(version, user.getAssessmentConsentAt() != null, user.getAssessmentConsentAt());
    }

    @Transactional
    public LocalDateTime recordConsent(String userId) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        if (user.getAssessmentConsentAt() == null) {
            user.setAssessmentConsentAt(LocalDateTime.now());
            userRepo.saveAndFlush(user);
        }
        return user.getAssessmentConsentAt();
    }

    @Transactional
    public SessionStartResult startOrResumeSession(
            String userId,
            AssessmentEnums.AssessmentLevel level,
            String parentSessionId,
            String idempotencyKey) {

        User user = lockUser(userId);
        if (user.getAssessmentConsentAt() == null) {
            throw new IllegalStateException("Explicit informed consent is required before starting an assessment session.");
        }

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<PgAssessmentSession> byKey = sessionRepo.findByUserIdAndIdempotencyKey(userId, idempotencyKey.trim());
            if (byKey.isPresent()) {
                return new SessionStartResult(byKey.get(), true);
            }
        }

        // Resume existing IN_PROGRESS session for this level
        Optional<PgAssessmentSession> active = sessionRepo
                .findFirstByUserIdAndLevelAndStatusOrderByLastActivityAtDesc(
                        userId, level, AssessmentEnums.SessionStatus.IN_PROGRESS);
        if (active.isPresent()) {
            return new SessionStartResult(active.get(), true);
        }

        PgAssessmentVersion version = requirePublishedVersion();
        List<String> assignedCodes;
        List<String> triggeredRules = List.of();
        PgAssessmentSession parentSession = null;

        if (level == AssessmentEnums.AssessmentLevel.LEVEL_1) {
            assignedCodes = itemRepo.findByVersionIdAndLevelAndIsActiveTrueOrderByDisplayOrderAsc(
                            version.getId(), AssessmentEnums.AssessmentLevel.LEVEL_1)
                    .stream().map(PgAssessmentItem::getItemCode).toList();
            if (assignedCodes.isEmpty()) {
                throw new IllegalStateException("Published assessment version has no active Level 1 items.");
            }
        } else {
            // Level 2 requires a completed Level 1 parent session owned by this user
            parentSession = resolveCompletedLevel1Parent(userId, parentSessionId);
            StudentInterestProfile parentProfile = profileRepo.findBySessionId(parentSession.getId())
                    .orElseThrow(() -> new IllegalStateException("Parent Level 1 session has no computed profile."));

            Map<String, DimensionCoverage> covMap = readCoverageMap(parentProfile.getDimensionCoverageJson());
            Map<String, Integer> l1Counts = new HashMap<>();
            for (String d : AdaptiveBranchingEngine.RIASEC_ORDER) {
                DimensionCoverage dc = covMap.get(d);
                l1Counts.put(d, dc != null ? dc.l1Answered() : 0);
            }
            Set<String> answeredL1Codes = new HashSet<>();
            for (PgAssessmentResponse r : responseRepo.findBySessionIdOrderByAnsweredAtAsc(parentSession.getId())) {
                answeredL1Codes.add(r.getItem().getItemCode());
            }

            List<PgAdaptiveRule> rules = ruleRepo.findByVersionIdAndIsActiveTrueOrderByPriorityAsc(version.getId());
            List<PgAssessmentItem> l2Items = itemRepo.findByVersionIdAndLevelAndIsActiveTrueOrderByDisplayOrderAsc(
                    version.getId(), AssessmentEnums.AssessmentLevel.LEVEL_2);

            AdaptiveBranchingEngine.BranchingResult branch = branchingEngine.evaluate(
                    rules, l2Items, extractRiasecMap(parentProfile), l1Counts, answeredL1Codes);

            if (branch.recommended()) {
                assignedCodes = branch.assignedItemCodes();
                triggeredRules = branch.triggeredRuleCodes();
            } else {
                // Optional full Level 2 discovery if student explicitly chooses it even when no rule triggered
                assignedCodes = l2Items.stream().map(PgAssessmentItem::getItemCode).toList();
            }
        }

        LocalDateTime now = LocalDateTime.now();
        PgAssessmentSession created = sessionRepo.saveAndFlush(PgAssessmentSession.builder()
                .id(newId("sess"))
                .user(user)
                .version(version)
                .level(level)
                .parentSession(parentSession)
                .status(AssessmentEnums.SessionStatus.IN_PROGRESS)
                .assignedItemCodesJson(toJson(assignedCodes))
                .triggeredRuleCodesJson(toJson(triggeredRules))
                .answeredCount(0)
                .totalAssignedCount(assignedCodes.size())
                .idempotencyKey(idempotencyKey != null && !idempotencyKey.isBlank() ? idempotencyKey.trim() : null)
                .startedAt(now)
                .lastActivityAt(now)
                .build());
        return new SessionStartResult(created, false);
    }

    @Transactional
    public PgAssessmentResponse saveResponse(String userId, String sessionId, String itemId, String optionId) {
        PgAssessmentSession session = lockOwnedSession(sessionId, userId);
        if (session.getStatus() != AssessmentEnums.SessionStatus.IN_PROGRESS) {
            throw new IllegalStateException("Cannot modify responses on a session in status: " + session.getStatus());
        }

        PgAssessmentItem item = itemRepo.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment item not found: " + itemId));

        List<String> assigned = readStringList(session.getAssignedItemCodesJson());
        if (!assigned.contains(item.getItemCode())) {
            throw new IllegalArgumentException("Item '" + item.getItemCode() + "' is not assigned to session " + sessionId);
        }

        PgAssessmentOption option = optionRepo.findById(optionId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment option not found: " + optionId));
        if (!option.getItem().getId().equals(item.getId())) {
            throw new IllegalArgumentException("Option does not belong to item '" + item.getItemCode() + "'.");
        }

        LocalDateTime now = LocalDateTime.now();
        PgAssessmentResponse resp = responseRepo.findBySessionIdAndItemId(sessionId, itemId)
                .orElseGet(() -> PgAssessmentResponse.builder()
                        .id(newId("resp"))
                        .session(session)
                        .item(item)
                        .answeredAt(now)
                        .build());

        resp.setOption(option);
        resp.setNumericValue(option.getNumericValue());
        resp.setUpdatedAt(now);
        PgAssessmentResponse saved = responseRepo.saveAndFlush(resp);

        session.setAnsweredCount((int) responseRepo.countBySessionId(sessionId));
        session.setLastActivityAt(now);
        sessionRepo.saveAndFlush(session);
        return saved;
    }

    @Transactional
    public CompletionResult completeSession(String userId, String sessionId) {
        PgAssessmentSession session = lockOwnedSession(sessionId, userId);
        if (session.getStatus() == AssessmentEnums.SessionStatus.COMPLETED) {
            throw new IllegalStateException("Assessment session is already completed and frozen.");
        }
        if (session.getStatus() != AssessmentEnums.SessionStatus.IN_PROGRESS) {
            throw new IllegalStateException("Only IN_PROGRESS sessions can be completed. Current status=" + session.getStatus());
        }

        // Gather Level 1 responses (+ Level 2 responses if this is a LEVEL_2 session)
        List<PgAssessmentResponse> l1Responses;
        List<PgAssessmentResponse> l2Responses;
        List<String> l2AssignedCodes;

        if (session.getLevel() == AssessmentEnums.AssessmentLevel.LEVEL_1) {
            l1Responses = responseRepo.findBySessionIdOrderByAnsweredAtAsc(session.getId());
            l2Responses = List.of();
            l2AssignedCodes = List.of();
        } else {
            PgAssessmentSession parent = session.getParentSession();
            if (parent == null) {
                throw new IllegalStateException("Level 2 session is missing its parent Level 1 session reference.");
            }
            l1Responses = responseRepo.findBySessionIdOrderByAnsweredAtAsc(parent.getId());
            l2Responses = responseRepo.findBySessionIdOrderByAnsweredAtAsc(session.getId());
            l2AssignedCodes = readStringList(session.getAssignedItemCodesJson());
        }

        // Compute RIASEC dimension scores (minimum 2/3 Level 1 items required; equal weight across L1+L2)
        Map<String, List<Integer>> l1Values = new LinkedHashMap<>();
        Map<String, List<Integer>> l2Values = new LinkedHashMap<>();
        Map<String, Integer> l2AssignedCount = new LinkedHashMap<>();
        Map<String, BigDecimal> workValues = new LinkedHashMap<>();

        for (String d : AdaptiveBranchingEngine.RIASEC_ORDER) {
            l1Values.put(d, new ArrayList<>());
            l2Values.put(d, new ArrayList<>());
            l2AssignedCount.put(d, 0);
        }

        for (PgAssessmentItem item : itemRepo.findByVersionIdAndLevelAndIsActiveTrueOrderByDisplayOrderAsc(
                session.getVersion().getId(), AssessmentEnums.AssessmentLevel.LEVEL_2)) {
            if (l2AssignedCodes.contains(item.getItemCode())) {
                l2AssignedCount.merge(item.getDimensionCode().toUpperCase(Locale.ROOT), 1, Integer::sum);
            }
        }

        for (PgAssessmentResponse r : l1Responses) {
            PgAssessmentItem item = r.getItem();
            if (item.getConstructDomain() == AssessmentEnums.ConstructDomain.RIASEC) {
                l1Values.computeIfAbsent(item.getDimensionCode().toUpperCase(Locale.ROOT), k -> new ArrayList<>())
                        .add(r.getNumericValue());
            } else if (item.getConstructDomain() == AssessmentEnums.ConstructDomain.WORK_VALUE) {
                workValues.put(item.getDimensionCode(), normalizeMean(List.of(r.getNumericValue())));
            }
        }
        for (PgAssessmentResponse r : l2Responses) {
            PgAssessmentItem item = r.getItem();
            if (item.getConstructDomain() == AssessmentEnums.ConstructDomain.RIASEC) {
                l2Values.computeIfAbsent(item.getDimensionCode().toUpperCase(Locale.ROOT), k -> new ArrayList<>())
                        .add(r.getNumericValue());
            }
        }

        Map<String, BigDecimal> riasecScores = new LinkedHashMap<>();
        Map<String, DimensionCoverage> coverage = new LinkedHashMap<>();
        Map<String, Integer> l1CountMap = new LinkedHashMap<>();
        int totalAnsweredAll = 0;
        int totalAssignedAll = 0;

        for (String d : AdaptiveBranchingEngine.RIASEC_ORDER) {
            List<Integer> v1 = l1Values.getOrDefault(d, List.of());
            List<Integer> v2 = l2Values.getOrDefault(d, List.of());
            int assignedL2 = l2AssignedCount.getOrDefault(d, 0);
            int totalAss = EXPECTED_L1_ITEMS_PER_DIM + assignedL2;
            int totalAns = v1.size() + v2.size();
            totalAssignedAll += totalAss;
            totalAnsweredAll += totalAns;
            l1CountMap.put(d, v1.size());

            double covPct = totalAss > 0 ? round2((totalAns * 100.0) / totalAss) : 0.0;
            coverage.put(d, new DimensionCoverage(
                    EXPECTED_L1_ITEMS_PER_DIM, v1.size(), assignedL2, v2.size(), totalAss, totalAns, covPct));

            // Strict eligibility: >= 2/3 Level 1 items required; 0/3 or 1/3 stays NULL even if L2 answered
            if (v1.size() >= MIN_L1_ITEMS_FOR_ELIGIBILITY) {
                List<Integer> combined = new ArrayList<>(v1);
                combined.addAll(v2);
                riasecScores.put(d, normalizeMean(combined));
            } else {
                riasecScores.put(d, null);
            }
        }

        BigDecimal overallCov = BigDecimal.valueOf(
                totalAssignedAll > 0 ? round2((totalAnsweredAll * 100.0) / totalAssignedAll) : 0.0)
                .setScale(2, RoundingMode.HALF_UP);

        // Atomically mark prior current profile(s) non-current ONLY upon successful completion
        for (StudentInterestProfile prev : profileRepo.findByUserIdOrderByCreatedAtDesc(userId)) {
            if (Boolean.TRUE.equals(prev.getIsCurrent())) {
                prev.setIsCurrent(false);
                profileRepo.saveAndFlush(prev);
            }
        }

        LocalDateTime now = LocalDateTime.now();
        session.setStatus(AssessmentEnums.SessionStatus.COMPLETED);
        session.setCompletedAt(now);
        session.setLastActivityAt(now);
        session.setAnsweredCount((int) responseRepo.countBySessionId(session.getId()));
        PgAssessmentSession savedSession = sessionRepo.saveAndFlush(session);

        StudentInterestProfile savedProfile = profileRepo.saveAndFlush(StudentInterestProfile.builder()
                .id(newId("sip"))
                .user(session.getUser())
                .session(savedSession)
                .version(session.getVersion())
                .isCurrent(true)
                .isExploratory(Boolean.TRUE.equals(session.getVersion().getIsExploratory()))
                .rScore(riasecScores.get("R"))
                .iScore(riasecScores.get("I"))
                .aScore(riasecScores.get("A"))
                .sScore(riasecScores.get("S"))
                .eScore(riasecScores.get("E"))
                .cScore(riasecScores.get("C"))
                .dimensionCoverageJson(toJson(coverage))
                .workValuesJson(workValues.isEmpty() ? null : toJson(workValues))
                .overallCoveragePct(overallCov)
                .build());

        AdaptiveBranchingEngine.BranchingResult level2Rec = null;
        if (session.getLevel() == AssessmentEnums.AssessmentLevel.LEVEL_1) {
            Set<String> answeredL1Codes = new HashSet<>();
            l1Responses.forEach(r -> answeredL1Codes.add(r.getItem().getItemCode()));
            level2Rec = branchingEngine.evaluate(
                    ruleRepo.findByVersionIdAndIsActiveTrueOrderByPriorityAsc(session.getVersion().getId()),
                    itemRepo.findByVersionIdAndLevelAndIsActiveTrueOrderByDisplayOrderAsc(
                            session.getVersion().getId(), AssessmentEnums.AssessmentLevel.LEVEL_2),
                    riasecScores,
                    l1CountMap,
                    answeredL1Codes);
        }

        return new CompletionResult(savedSession, savedProfile, level2Rec);
    }

    @Transactional(readOnly = true)
    public StudentInterestProfile getCurrentProfile(String userId) {
        return profileRepo.findFirstByUserIdAndIsCurrentTrueOrderByCreatedAtDesc(userId)
                .orElseThrow(() -> new ResourceNotFoundException("No completed progressive assessment profile found."));
    }

    @Transactional(readOnly = true)
    public List<PgAssessmentSession> listSessions(String userId) {
        return sessionRepo.findByUserIdOrderByStartedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public PgAssessmentSession getOwnedSession(String userId, String sessionId) {
        return sessionRepo.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment session not found: " + sessionId));
    }

    @Transactional(readOnly = true)
    public List<PgAssessmentItem> getAssignedItems(PgAssessmentSession session) {
        List<String> codes = readStringList(session.getAssignedItemCodesJson());
        List<PgAssessmentItem> all = itemRepo.findByVersionIdAndIsActiveTrueOrderByDisplayOrderAsc(session.getVersion().getId());
        Map<String, PgAssessmentItem> byCode = new HashMap<>();
        all.forEach(i -> byCode.put(i.getItemCode(), i));
        List<PgAssessmentItem> result = new ArrayList<>();
        for (String c : codes) {
            PgAssessmentItem i = byCode.get(c);
            if (i != null) result.add(i);
        }
        return result;
    }

    @Transactional(readOnly = true)
    public AdaptiveBranchingEngine.BranchingResult evaluateLevel2Recommendation(StudentInterestProfile profile) {
        Map<String, DimensionCoverage> cov = readCoverageMap(profile.getDimensionCoverageJson());
        Map<String, Integer> l1Counts = new HashMap<>();
        for (String d : AdaptiveBranchingEngine.RIASEC_ORDER) {
            l1Counts.put(d, cov.containsKey(d) ? cov.get(d).l1Answered() : 0);
        }
        return branchingEngine.evaluate(
                ruleRepo.findByVersionIdAndIsActiveTrueOrderByPriorityAsc(profile.getVersion().getId()),
                itemRepo.findByVersionIdAndLevelAndIsActiveTrueOrderByDisplayOrderAsc(
                        profile.getVersion().getId(), AssessmentEnums.AssessmentLevel.LEVEL_2),
                extractRiasecMap(profile),
                l1Counts,
                Set.of());
    }

    public static Map<String, BigDecimal> extractRiasecMap(StudentInterestProfile p) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        m.put("R", p.getRScore());
        m.put("I", p.getIScore());
        m.put("A", p.getAScore());
        m.put("S", p.getSScore());
        m.put("E", p.getEScore());
        m.put("C", p.getCScore());
        return m;
    }

    public Map<String, DimensionCoverage> readCoverageMap(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    public Map<String, BigDecimal> readWorkValues(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    public List<String> readStringList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private PgAssessmentSession resolveCompletedLevel1Parent(String userId, String parentSessionId) {
        if (parentSessionId != null && !parentSessionId.isBlank()) {
            PgAssessmentSession s = sessionRepo.findByIdAndUserId(parentSessionId.trim(), userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Parent Level 1 session not found: " + parentSessionId));
            if (s.getLevel() != AssessmentEnums.AssessmentLevel.LEVEL_1 || s.getStatus() != AssessmentEnums.SessionStatus.COMPLETED) {
                throw new IllegalStateException("Parent session must be a COMPLETED Level 1 session.");
            }
            return s;
        }
        return sessionRepo.findFirstByUserIdAndLevelAndStatusOrderByLastActivityAtDesc(
                        userId, AssessmentEnums.AssessmentLevel.LEVEL_1, AssessmentEnums.SessionStatus.COMPLETED)
                .orElseThrow(() -> new IllegalStateException("Complete Level 1 Quick Discovery before starting Level 2."));
    }

    private PgAssessmentVersion requirePublishedVersion() {
        return versionRepo.findFirstByInstrumentStatusOrderByPublishedAtDesc(AssessmentEnums.InstrumentStatus.PUBLISHED)
                .orElseThrow(() -> new ResourceNotFoundException("No published progressive assessment version available."));
    }

    private User lockUser(String userId) {
        User u = entityManager.find(User.class, userId, LockModeType.PESSIMISTIC_WRITE);
        if (u == null) throw new ResourceNotFoundException("User not found: " + userId);
        return u;
    }

    private PgAssessmentSession lockOwnedSession(String sessionId, String userId) {
        PgAssessmentSession s = entityManager.find(PgAssessmentSession.class, sessionId, LockModeType.PESSIMISTIC_WRITE);
        if (s == null || !s.getUser().getId().equals(userId)) {
            throw new ResourceNotFoundException("Assessment session not found: " + sessionId);
        }
        return s;
    }

    static BigDecimal normalizeMean(List<Integer> values) {
        double mean = values.stream().mapToInt(Integer::intValue).average().orElse(0.0);
        return BigDecimal.valueOf((mean / 4.0) * 100.0).setScale(2, RoundingMode.HALF_UP);
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize assessment JSON", e);
        }
    }

    private static String newId(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
    }
}
