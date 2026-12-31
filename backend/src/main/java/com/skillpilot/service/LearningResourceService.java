package com.skillpilot.service;

import com.skillpilot.dto.request.AdminLearningResourceRequest;
import com.skillpilot.dto.request.UserResourceTrackRequest;
import com.skillpilot.dto.response.LearningResourceResponse;
import com.skillpilot.entity.*;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.DuplicateResourceException;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class LearningResourceService {

    private final LearningResourceRepository resourceRepository;
    private final LearningResourceSkillRepository resourceSkillRepository;
    private final RoadmapTaskResourceRepository taskResourceRepository;
    private final UserResourceInteractionRepository interactionRepository;
    private final RoadmapTaskRepository taskRepository;
    private final SkillRepository skillRepository;
    private final UserRepository userRepository;
    private final LearningResourceResolver resolver;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private LearningResourceHttpVerifier httpVerifier;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.skillpilot.service.analytics.ProductAnalyticsService analyticsService;

    private static final Set<String> TRACKING_PARAMS = Set.of(
            "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
            "ref", "fbclid", "gclid", "source", "mc_cid", "mc_eid"
    );

    /**
     * Normalizes a URL: trims whitespace, lowercases scheme/host, removes tracking parameters,
     * strips trailing slashes on non-root paths.
     */
    public static String normalizeUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new BadRequestException("Resource URL cannot be empty.");
        }
        try {
            URI uri = URI.create(rawUrl.trim());
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
                throw new BadRequestException("Invalid URL scheme. Only HTTP and HTTPS are permitted.");
            }
            scheme = scheme.toLowerCase(Locale.ROOT);

            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                throw new BadRequestException("Invalid URL host.");
            }
            host = host.toLowerCase(Locale.ROOT);

            int port = uri.getPort();
            String portPart = (port != -1 && port != 80 && port != 443) ? ":" + port : "";

            String path = uri.getPath();
            if (path == null || path.isBlank()) {
                path = "/";
            } else if (path.length() > 1 && path.endsWith("/")) {
                path = path.substring(0, path.length() - 1);
            }

            // Filter tracking parameters from query
            String query = uri.getQuery();
            String cleanQuery = "";
            if (query != null && !query.isBlank()) {
                Map<String, String> queryParams = new LinkedHashMap<>();
                for (String param : query.split("&")) {
                    String[] pair = param.split("=", 2);
                    String key = URLDecoder.decode(pair[0], StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
                    if (!TRACKING_PARAMS.contains(key)) {
                        String value = pair.length > 1 ? URLDecoder.decode(pair[1], StandardCharsets.UTF_8) : "";
                        queryParams.put(key, value);
                    }
                }
                if (!queryParams.isEmpty()) {
                    cleanQuery = "?" + queryParams.entrySet().stream()
                            .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) +
                                    (e.getValue().isEmpty() ? "" : "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8)))
                            .collect(Collectors.joining("&"));
                }
            }

            return scheme + "://" + host + portPart + path + cleanQuery;
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Malformed URL format: " + e.getMessage());
        }
    }

    /**
     * Retrieves ranked learning resources for a specific skill.
     */
    @Transactional(readOnly = true)
    public List<LearningResourceResponse> getResourcesForSkill(String skillId, String userId) {
        Skill skill = skillRepository.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill", "id", skillId));

        List<LearningResourceSkill> mappings = resourceSkillRepository.findBySkillIdAndResourceStatus(
                skillId, LearningResourceStatus.ACTIVE);

        List<LearningResourceResolver.Candidate> candidates = mappings.stream()
                .map(m -> new LearningResourceResolver.Candidate(
                        m.getResource(), m.getRelevance(), m.getCoverage(), null))
                .collect(Collectors.toList());

        List<LearningResourceResponse> responses = resolver.resolve(null, skill, 2, candidates, 5);
        enrichUserInteractions(responses, userId, null);
        return responses;
    }

    /**
     * Validates that the caller owns the task AND, when skillId is provided,
     * that skillId matches the task's actual milestone canonical skill.
     */
    @Transactional(readOnly = true)
    public void validateTaskSkillConsistency(String userId, String taskId, String skillId) {
        RoadmapTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("RoadmapTask", "id", taskId));
        if (userId != null && task.getMilestone() != null
                && task.getMilestone().getPhase() != null
                && task.getMilestone().getPhase().getRoadmap() != null
                && task.getMilestone().getPhase().getRoadmap().getUser() != null
                && !userId.equals(task.getMilestone().getPhase().getRoadmap().getUser().getId())) {
            throw new com.skillpilot.exception.ForbiddenException("You are not authorized to access resources for this task.");
        }
        if (skillId != null && !skillId.isBlank()) {
            Skill actualSkill = task.getMilestone() != null ? task.getMilestone().getSkill() : null;
            if (actualSkill == null || !actualSkill.getId().equalsIgnoreCase(skillId.trim())) {
                throw new BadRequestException("Supplied skillId does not match the skill associated with this roadmap task.");
            }
        }
    }

    /**
     * Retrieves ranked learning resources for a specific roadmap task.
     */
    @Transactional(readOnly = true)
    public List<LearningResourceResponse> getResourcesForTask(String userId, String taskId) {
        RoadmapTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("RoadmapTask", "id", taskId));

        // Enforce task ownership when roadmap hierarchy is present
        if (userId != null && task.getMilestone() != null
                && task.getMilestone().getPhase() != null
                && task.getMilestone().getPhase().getRoadmap() != null
                && task.getMilestone().getPhase().getRoadmap().getUser() != null
                && !userId.equals(task.getMilestone().getPhase().getRoadmap().getUser().getId())) {
            throw new com.skillpilot.exception.ForbiddenException("You are not authorized to access resources for this task.");
        }

        RoadmapMilestone milestone = task.getMilestone();
        Skill skill = milestone != null ? milestone.getSkill() : null;
        Integer targetLevel = milestone != null ? milestone.getTargetLevel() : 2;

        Map<String, LearningResourceResolver.Candidate> candidateMap = new HashMap<>();

        // 1. Explicit task mappings
        List<RoadmapTaskResource> explicitTaskResources = taskResourceRepository.findByTaskIdAndResourceStatus(
                taskId, LearningResourceStatus.ACTIVE);
        for (RoadmapTaskResource tr : explicitTaskResources) {
            candidateMap.put(tr.getResource().getId(), new LearningResourceResolver.Candidate(
                    tr.getResource(), LearningResourceRelevance.PRIMARY, "Direct task curriculum", tr.getRelationshipType()));
        }

        // 2. Skill-level mappings
        if (skill != null) {
            List<LearningResourceSkill> skillMappings = resourceSkillRepository.findBySkillIdAndResourceStatus(
                    skill.getId(), LearningResourceStatus.ACTIVE);
            for (LearningResourceSkill sm : skillMappings) {
                if (!candidateMap.containsKey(sm.getResource().getId())) {
                    candidateMap.put(sm.getResource().getId(), new LearningResourceResolver.Candidate(
                            sm.getResource(), sm.getRelevance(), sm.getCoverage(), null));
                }
            }
        }

        List<LearningResourceResolver.Candidate> candidates = new ArrayList<>(candidateMap.values());
        List<LearningResourceResponse> responses = resolver.resolve(task, skill, targetLevel, candidates, 3);
        enrichUserInteractions(responses, userId, taskId);
        return responses;
    }

    /**
     * Records user resource interaction (OPENED, SAVED, feedback).
     * INVARIANT: strictly does NOT modify task completion or skill proficiency!
     */
    @Transactional
    public LearningResourceResponse trackInteraction(String userId, String resourceId, UserResourceTrackRequest req) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        LearningResource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> new ResourceNotFoundException("LearningResource", "id", resourceId));

        LearningResourceInteractionType interactionType;
        try {
            interactionType = LearningResourceInteractionType.valueOf(req.getInteractionType().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid interactionType. Must be OPENED, SAVED, HELPFUL, or NOT_HELPFUL.");
        }

        LearningResourceFeedback feedback = null;
        if (interactionType == LearningResourceInteractionType.HELPFUL) {
            feedback = LearningResourceFeedback.HELPFUL;
        } else if (interactionType == LearningResourceInteractionType.NOT_HELPFUL) {
            feedback = LearningResourceFeedback.NOT_HELPFUL;
        } else if (req.getFeedback() != null && !req.getFeedback().isBlank()) {
            try {
                feedback = LearningResourceFeedback.valueOf(req.getFeedback().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("Invalid feedback. Must be HELPFUL or NOT_HELPFUL.");
            }
        }

        Optional<UserResourceInteraction> existingOpt = req.getTaskId() != null
                ? interactionRepository.findByUserIdAndResourceIdAndTaskIdAndInteractionType(userId, resourceId, req.getTaskId(), interactionType)
                : interactionRepository.findByUserIdAndResourceIdAndInteractionType(userId, resourceId, interactionType);

        UserResourceInteraction interaction;
        if (existingOpt.isPresent()) {
            interaction = existingOpt.get();
            if (feedback != null) {
                interaction.setFeedback(feedback);
            }
        } else {
            interaction = UserResourceInteraction.builder()
                    .id(UUID.randomUUID().toString())
                    .user(user)
                    .resource(resource)
                    .taskId(req.getTaskId())
                    .interactionType(interactionType)
                    .feedback(feedback)
                    .build();
        }
        interactionRepository.save(interaction);

        log.info("Recorded resource interaction: user={} resource={} type={} task={}",
                userId, resourceId, interactionType, req.getTaskId());

        if (analyticsService != null) {
            try {
                String eventName = (interactionType == LearningResourceInteractionType.SAVED)
                        ? com.skillpilot.service.analytics.ProductEventTaxonomy.RESOURCE_SAVED
                        : com.skillpilot.service.analytics.ProductEventTaxonomy.RESOURCE_OPENED;
                analyticsService.recordEvent(
                        eventName,
                        userId,
                        "BACKEND",
                        "RESOURCES",
                        "RESOURCE",
                        resourceId,
                        java.util.Map.of("resourceTitle", resource.getTitle(), "taskId", req.getTaskId() != null ? req.getTaskId() : ""),
                        null,
                        null
                );
            } catch (Exception ignored) {}
        }

        // Return refreshed resource DTO (feedback actions do NOT mark isOpened=true)
        LearningResourceResponse res = toBaseResponse(resource);
        res.setIsSaved(interactionType == LearningResourceInteractionType.SAVED);
        res.setIsOpened(interactionType == LearningResourceInteractionType.OPENED);
        res.setUserFeedback(feedback != null ? feedback.name() : null);
        return res;
    }

    /**
     * Un-saves / removes a saved bookmark.
     */
    @Transactional
    public void unsaveResource(String userId, String resourceId) {
        Optional<UserResourceInteraction> savedOpt = interactionRepository.findByUserIdAndResourceIdAndInteractionType(
                userId, resourceId, LearningResourceInteractionType.SAVED);
        savedOpt.ifPresent(interactionRepository::delete);

        if (analyticsService != null) {
            try {
                analyticsService.recordEvent(
                        com.skillpilot.service.analytics.ProductEventTaxonomy.RESOURCE_UNSAVED,
                        userId,
                        "BACKEND",
                        "RESOURCES",
                        "RESOURCE",
                        resourceId,
                        null,
                        null,
                        null
                );
            } catch (Exception ignored) {}
        }
    }

    /**
     * Retrieves all saved resources for a user.
     */
    @Transactional(readOnly = true)
    public List<LearningResourceResponse> getSavedResources(String userId) {
        List<UserResourceInteraction> saved = interactionRepository.findByUserIdAndInteractionType(
                userId, LearningResourceInteractionType.SAVED);

        return saved.stream()
                .map(i -> {
                    LearningResourceResponse r = toBaseResponse(i.getResource());
                    r.setIsSaved(true);
                    r.setUserFeedback(i.getFeedback() != null ? i.getFeedback().name() : null);
                    return r;
                })
                .collect(Collectors.toList());
    }

    // ==========================================
    // ADMIN GOVERNANCE
    // ==========================================

    @Transactional(readOnly = true)
    public List<LearningResourceResponse> getAllResourcesAdmin(String search, String statusStr, String skillId) {
        LearningResourceStatus status = null;
        if (statusStr != null && !statusStr.isBlank()) {
            try {
                status = LearningResourceStatus.valueOf(statusStr.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {}
        }

        List<LearningResource> resources = resourceRepository.searchAdmin(
                search != null && !search.isBlank() ? search : null, status);

        if (skillId != null && !skillId.isBlank()) {
            resources = resources.stream()
                    .filter(r -> r.getResourceSkills().stream()
                            .anyMatch(s -> s.getSkill().getId().equalsIgnoreCase(skillId)))
                    .collect(Collectors.toList());
        }

        return resources.stream().map(this::toBaseResponse).collect(Collectors.toList());
    }

    @Transactional
    public LearningResourceResponse createResource(AdminLearningResourceRequest req) {
        String normalizedUrl = normalizeUrl(req.getUrl());

        if (resourceRepository.existsByUrl(normalizedUrl)) {
            throw new DuplicateResourceException("A learning resource with this URL already exists: " + normalizedUrl);
        }

        LearningResourceType type;
        try {
            type = LearningResourceType.valueOf(req.getResourceType().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid resourceType: " + req.getResourceType());
        }

        LearningResourceDifficulty diff = LearningResourceDifficulty.ALL_LEVELS;
        if (req.getDifficulty() != null && !req.getDifficulty().isBlank()) {
            try {
                diff = LearningResourceDifficulty.valueOf(req.getDifficulty().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {}
        }

        LearningResourceAccessType access = LearningResourceAccessType.FREE;
        if (req.getAccessType() != null && !req.getAccessType().isBlank()) {
            try {
                access = LearningResourceAccessType.valueOf(req.getAccessType().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {}
        }

        Boolean isFree = req.getIsFree();
        if (isFree == null) {
            isFree = access == LearningResourceAccessType.FREE;
        }

        LearningResourceStatus status = LearningResourceStatus.ACTIVE;
        if (req.getStatus() != null && !req.getStatus().isBlank()) {
            try {
                status = LearningResourceStatus.valueOf(req.getStatus().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {}
        }

        String id = req.getId() != null && !req.getId().isBlank() ? req.getId() : UUID.randomUUID().toString();

        String source = req.getSource() != null && !req.getSource().isBlank() ? req.getSource() : "CURATED";
        String authority = "OFFICIAL_DOCS".equalsIgnoreCase(source) ? "OFFICIAL_DOCUMENTATION" : "CURATED_REFERENCE";

        LearningResource resource = LearningResource.builder()
                .id(id)
                .title(req.getTitle().trim())
                .provider(req.getProvider().trim())
                .url(normalizedUrl)
                .resourceType(type)
                .description(req.getDescription())
                .difficulty(diff)
                .language(req.getLanguage() != null && !req.getLanguage().isBlank() ? req.getLanguage() : "en")
                .estimatedMinutes(req.getEstimatedMinutes())
                .accessType(access)
                .isFree(isFree)
                .source(source)
                .sourceAuthority(authority)
                .status(status)
                .verificationStatus("UNVERIFIED")
                .verificationMethod("NONE")
                .lastVerifiedAt(null)
                .build();

        resourceRepository.save(resource);

        // Map skills
        if (req.getSkillMappings() != null) {
            for (AdminLearningResourceRequest.SkillMappingItem m : req.getSkillMappings()) {
                Skill skill = skillRepository.findById(m.getSkillId())
                        .orElseThrow(() -> new ResourceNotFoundException("Skill", "id", m.getSkillId()));
                LearningResourceRelevance rel = LearningResourceRelevance.PRIMARY;
                if (m.getRelevance() != null && !m.getRelevance().isBlank()) {
                    try {
                        rel = LearningResourceRelevance.valueOf(m.getRelevance().toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException ignored) {}
                }
                LearningResourceSkill lrs = LearningResourceSkill.builder()
                        .id(UUID.randomUUID().toString())
                        .resource(resource)
                        .skill(skill)
                        .relevance(rel)
                        .coverage(m.getCoverage())
                        .build();
                resourceSkillRepository.save(lrs);
            }
        }

        log.info("Admin created learning resource: id={} title={}", resource.getId(), resource.getTitle());
        return toBaseResponse(resource);
    }

    @Transactional
    public LearningResourceResponse updateResource(String id, AdminLearningResourceRequest req) {
        LearningResource resource = resourceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("LearningResource", "id", id));

        if (req.getUrl() != null && !req.getUrl().isBlank()) {
            String norm = normalizeUrl(req.getUrl());
            if (!norm.equalsIgnoreCase(resource.getUrl()) && resourceRepository.existsByUrl(norm)) {
                throw new DuplicateResourceException("Another resource already uses URL: " + norm);
            }
            resource.setUrl(norm);
        }

        if (req.getTitle() != null && !req.getTitle().isBlank()) {
            resource.setTitle(req.getTitle().trim());
        }
        if (req.getProvider() != null && !req.getProvider().isBlank()) {
            resource.setProvider(req.getProvider().trim());
        }
        if (req.getResourceType() != null && !req.getResourceType().isBlank()) {
            try {
                resource.setResourceType(LearningResourceType.valueOf(req.getResourceType().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {}
        }
        if (req.getDescription() != null) {
            resource.setDescription(req.getDescription());
        }
        if (req.getDifficulty() != null && !req.getDifficulty().isBlank()) {
            try {
                resource.setDifficulty(LearningResourceDifficulty.valueOf(req.getDifficulty().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {}
        }
        if (req.getAccessType() != null && !req.getAccessType().isBlank()) {
            try {
                resource.setAccessType(LearningResourceAccessType.valueOf(req.getAccessType().toUpperCase(Locale.ROOT)));
                if (resource.getAccessType() == LearningResourceAccessType.FREE) {
                    resource.setIsFree(true);
                }
            } catch (IllegalArgumentException ignored) {}
        }
        if (req.getIsFree() != null) {
            resource.setIsFree(req.getIsFree());
        }
        if (req.getEstimatedMinutes() != null) {
            resource.setEstimatedMinutes(req.getEstimatedMinutes());
        }
        if (req.getStatus() != null && !req.getStatus().isBlank()) {
            try {
                resource.setStatus(LearningResourceStatus.valueOf(req.getStatus().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {}
        }

        resourceRepository.save(resource);

        // Update skill mappings if provided
        if (req.getSkillMappings() != null) {
            resourceSkillRepository.deleteByResourceId(id);
            for (AdminLearningResourceRequest.SkillMappingItem m : req.getSkillMappings()) {
                Skill skill = skillRepository.findById(m.getSkillId())
                        .orElseThrow(() -> new ResourceNotFoundException("Skill", "id", m.getSkillId()));
                LearningResourceRelevance rel = LearningResourceRelevance.PRIMARY;
                if (m.getRelevance() != null && !m.getRelevance().isBlank()) {
                    try {
                        rel = LearningResourceRelevance.valueOf(m.getRelevance().toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException ignored) {}
                }
                LearningResourceSkill lrs = LearningResourceSkill.builder()
                        .id(UUID.randomUUID().toString())
                        .resource(resource)
                        .skill(skill)
                        .relevance(rel)
                        .coverage(m.getCoverage())
                        .build();
                resourceSkillRepository.save(lrs);
            }
        }

        return toBaseResponse(resource);
    }

    @Transactional
    public void deleteResource(String id) {
        LearningResource resource = resourceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("LearningResource", "id", id));
        // Soft delete / archive
        resource.setStatus(LearningResourceStatus.ARCHIVED);
        resourceRepository.save(resource);
        log.info("Archived learning resource: id={}", id);
    }

    @Transactional
    public LearningResourceResponse verifyResource(String id) {
        LearningResource resource = resourceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("LearningResource", "id", id));
        // Validate syntax first
        normalizeUrl(resource.getUrl());

        if (httpVerifier == null) {
            resource.setVerificationStatus("MANUAL_REVIEW_REQUIRED");
            resource.setVerificationMethod("NONE");
            resource.setLastVerificationAttemptAt(LocalDateTime.now());
            resource.setVerificationFailureReason("HTTP verifier unavailable in current runtime.");
            resourceRepository.save(resource);
            return toBaseResponse(resource);
        }

        LearningResourceHttpVerifier.VerificationResult vr = httpVerifier.verify(resource.getId(), resource.getUrl());
        resource.setVerificationStatus(vr.getStatus());
        resource.setVerificationMethod(vr.getMethod());
        resource.setLastVerificationAttemptAt(vr.getAttemptedAt());
        resource.setLastHttpStatus(vr.getHttpStatus());
        resource.setFinalCanonicalUrl(vr.getFinalCanonicalUrl());
        resource.setVerificationFailureReason(vr.getFailureReason());
        resource.setVerifierVersion(vr.getVerifierVersion());
        // Only record lastVerifiedAt when an actual HTTP verification succeeded
        if ("VERIFIED".equals(vr.getStatus())) {
            resource.setLastVerifiedAt(vr.getAttemptedAt());
        }
        resourceRepository.save(resource);
        return toBaseResponse(resource);
    }

    // --- Helpers ---

    private void enrichUserInteractions(List<LearningResourceResponse> responses, String userId, String taskId) {
        if (userId == null || responses.isEmpty()) return;

        Set<String> resourceIds = responses.stream().map(LearningResourceResponse::getId).collect(Collectors.toSet());
        List<UserResourceInteraction> interactions = interactionRepository.findByUserId(userId);

        Map<String, UserResourceInteraction> savedMap = new HashMap<>();
        Map<String, UserResourceInteraction> openedMap = new HashMap<>();

        for (UserResourceInteraction ui : interactions) {
            if (resourceIds.contains(ui.getResource().getId())) {
                if (ui.getInteractionType() == LearningResourceInteractionType.SAVED) {
                    savedMap.put(ui.getResource().getId(), ui);
                } else if (ui.getInteractionType() == LearningResourceInteractionType.OPENED) {
                    openedMap.put(ui.getResource().getId(), ui);
                }
            }
        }

        Map<String, LearningResourceInteractionType> feedbackMap = new HashMap<>();
        for (UserResourceInteraction ui : interactions) {
            if (resourceIds.contains(ui.getResource().getId())) {
                if (ui.getInteractionType() == LearningResourceInteractionType.HELPFUL
                        || ui.getInteractionType() == LearningResourceInteractionType.NOT_HELPFUL) {
                    feedbackMap.put(ui.getResource().getId(), ui.getInteractionType());
                }
            }
        }

        for (LearningResourceResponse res : responses) {
            UserResourceInteraction saved = savedMap.get(res.getId());
            UserResourceInteraction opened = openedMap.get(res.getId());

            res.setIsSaved(saved != null);
            res.setIsOpened(opened != null);
            if (feedbackMap.containsKey(res.getId())) {
                res.setUserFeedback(feedbackMap.get(res.getId()).name());
            } else if (saved != null && saved.getFeedback() != null) {
                res.setUserFeedback(saved.getFeedback().name());
            } else if (opened != null && opened.getFeedback() != null) {
                res.setUserFeedback(opened.getFeedback().name());
            }
        }
    }

    public LearningResourceResponse toBaseResponse(LearningResource r) {
        List<String> skillIds = resourceSkillRepository.findByResourceId(r.getId()).stream()
                .map(s -> s.getSkill().getId())
                .collect(Collectors.toList());

        return LearningResourceResponse.builder()
                .id(r.getId())
                .title(r.getTitle())
                .provider(r.getProvider())
                .url(r.getUrl())
                .resourceType(r.getResourceType().name())
                .description(r.getDescription())
                .difficulty(r.getDifficulty().name())
                .language(r.getLanguage())
                .estimatedMinutes(r.getEstimatedMinutes())
                .accessType(r.getAccessType().name())
                .isFree(r.getIsFree())
                .source(r.getSource())
                .status(r.getStatus().name())
                .lastVerifiedAt(r.getLastVerifiedAt())
                .verificationStatus(r.getVerificationStatus() != null ? r.getVerificationStatus() : "UNVERIFIED")
                .verificationMethod(r.getVerificationMethod() != null ? r.getVerificationMethod() : "NONE")
                .lastVerificationAttemptAt(r.getLastVerificationAttemptAt())
                .lastHttpStatus(r.getLastHttpStatus())
                .finalCanonicalUrl(r.getFinalCanonicalUrl())
                .verificationFailureReason(r.getVerificationFailureReason())
                .verifierVersion(r.getVerifierVersion())
                .sourceAuthority(r.getSourceAuthority() != null ? r.getSourceAuthority() : "CURATED_REFERENCE")
                .mappedSkillIds(skillIds)
                .isSaved(false)
                .isOpened(false)
                .build();
    }
}
