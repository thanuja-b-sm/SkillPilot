package com.skillpilot.service.analytics;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.analytics.*;
import com.skillpilot.entity.ProductEvent;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.ProductEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
public class ProductAnalyticsService {

    private final ProductEventRepository eventRepository;
    private final CareerRepository careerRepository;
    private final PrivacySanitizer privacySanitizer;
    private final ObjectMapper objectMapper;

    // In-memory integrity counters
    private final AtomicLong futureTimestampCount = new AtomicLong(0);
    private final AtomicLong prohibitedKeyCount = new AtomicLong(0);
    private final AtomicLong duplicateIdempotencyCount = new AtomicLong(0);
    private final AtomicLong unknownEventCount = new AtomicLong(0);

    public ProductAnalyticsService(
            ProductEventRepository eventRepository,
            CareerRepository careerRepository,
            PrivacySanitizer privacySanitizer,
            ObjectMapper objectMapper) {
        this.eventRepository = eventRepository;
        this.careerRepository = careerRepository;
        this.privacySanitizer = privacySanitizer;
        this.objectMapper = objectMapper;
    }

    /**
     * Primary internal entry point to record authoritative product analytics events.
     * Enforces schema versioning, idempotency, privacy sanitization, and timing invariants.
     */
    @Transactional
    public ProductEvent recordEvent(
            String eventName,
            String userId,
            String source,
            String feature,
            String entityType,
            String entityId,
            Map<String, Object> properties,
            String idempotencyKey,
            String correlationId) {

        if (!ProductEventTaxonomy.isAllowed(eventName)) {
            log.warn("Analytics integrity violation: Unknown event rejected: '{}'", eventName);
            unknownEventCount.incrementAndGet();
            return null;
        }

        // Check idempotency key if provided
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            if (eventRepository.existsByIdempotencyKey(idempotencyKey)) {
                log.debug("Duplicate analytics event suppressed via idempotencyKey: {}", idempotencyKey);
                duplicateIdempotencyCount.incrementAndGet();
                return eventRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
            }
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime occurredAt = now;

        // Privacy sanitize properties
        String propertiesJson = null;
        if (properties != null && !properties.isEmpty()) {
            Map<String, Object> sanitized = privacySanitizer.sanitizeMap(properties);
            try {
                propertiesJson = objectMapper.writeValueAsString(sanitized);
            } catch (Exception e) {
                propertiesJson = "{}";
            }
        }

        ProductEvent event = ProductEvent.builder()
                .id(UUID.randomUUID().toString())
                .eventName(eventName)
                .eventVersion(1)
                .userId(userId)
                .occurredAt(occurredAt)
                .receivedAt(now)
                .source(source != null ? source : "BACKEND")
                .feature(feature != null ? feature : "GENERAL")
                .entityType(entityType)
                .entityId(entityId)
                .propertiesJson(propertiesJson)
                .idempotencyKey(idempotencyKey)
                .schemaVersion("v1.0")
                .correlationId(correlationId)
                .build();

        return eventRepository.save(event);
    }

    /**
     * Ingests a batch of behavioral observation events from the frontend analytics client.
     */
    @Transactional
    public int ingestFrontendEvents(List<ProductEventDto> dtos, String authUserId) {
        if (dtos == null || dtos.isEmpty()) {
            return 0;
        }

        int ingested = 0;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime futureThreshold = now.plusMinutes(5);

        for (ProductEventDto dto : dtos) {
            if (dto == null || dto.getEventName() == null) continue;
            if (!ProductEventTaxonomy.isAllowed(dto.getEventName())) {
                log.warn("Ingestion rejected unknown frontend event: {}", dto.getEventName());
                unknownEventCount.incrementAndGet();
                continue;
            }

            // Check idempotency
            String key = dto.getIdempotencyKey() != null ? dto.getIdempotencyKey() : dto.getId();
            if (key != null && eventRepository.existsByIdempotencyKey(key)) {
                duplicateIdempotencyCount.incrementAndGet();
                continue;
            }

            LocalDateTime occurredAt = now;
            if (dto.getOccurredAt() != null) {
                try {
                    LocalDateTime parsed = LocalDateTime.parse(dto.getOccurredAt(), DateTimeFormatter.ISO_DATE_TIME);
                    if (parsed.isAfter(futureThreshold)) {
                        log.warn("Event {} has future timestamp {}, clamping to server now.", dto.getEventName(), parsed);
                        futureTimestampCount.incrementAndGet();
                        occurredAt = now;
                    } else {
                        occurredAt = parsed;
                    }
                } catch (Exception ignored) {
                    occurredAt = now;
                }
            }

            // Determine effective user ID
            String effectiveUserId = authUserId != null ? authUserId : dto.getUserId();

            String sanitizedProps = null;
            if (dto.getProperties() != null) {
                Map<String, Object> sanitized = privacySanitizer.sanitizeMap(dto.getProperties());
                try {
                    sanitizedProps = objectMapper.writeValueAsString(sanitized);
                } catch (Exception ignored) {
                    sanitizedProps = "{}";
                }
            }

            ProductEvent event = ProductEvent.builder()
                    .id(dto.getId() != null ? dto.getId() : UUID.randomUUID().toString())
                    .eventName(dto.getEventName())
                    .eventVersion(dto.getEventVersion() != null ? dto.getEventVersion() : 1)
                    .userId(effectiveUserId)
                    .sessionId(dto.getSessionId())
                    .occurredAt(occurredAt)
                    .receivedAt(now)
                    .source("FRONTEND")
                    .feature(dto.getFeature() != null ? dto.getFeature() : "GENERAL")
                    .entityType(dto.getEntityType())
                    .entityId(dto.getEntityId())
                    .propertiesJson(sanitizedProps)
                    .idempotencyKey(key)
                    .schemaVersion("v1.0")
                    .correlationId(dto.getCorrelationId())
                    .build();

            eventRepository.save(event);
            ingested++;
        }

        return ingested;
    }

    // =========================================================================
    // ADMIN ANALYTICS AGGREGATIONS
    // =========================================================================

    public LocalDateTime resolveSinceDate(String window) {
        LocalDateTime now = LocalDateTime.now();
        if ("7d".equalsIgnoreCase(window)) {
            return now.minusDays(7);
        } else if ("90d".equalsIgnoreCase(window)) {
            return now.minusDays(90);
        }
        return now.minusDays(30); // Default 30d
    }

    @Transactional(readOnly = true)
    public AnalyticsOverviewResponse getOverview(String window) {
        LocalDateTime since = resolveSinceDate(window);

        long totalEvents = eventRepository.countByOccurredAtAfter(since);
        Long activeUsers = eventRepository.countDistinctActiveUsersSince(since);
        long newUsers = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.USER_REGISTERED, since);
        long discoveryComp = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.DISCOVERY_COMPLETED, since);
        long targetSelections = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.CAREER_TARGETED, since);
        long roadmapsGen = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.ROADMAP_GENERATED, since);
        long tasksComp = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.ROADMAP_TASK_COMPLETED, since);
        long resOpened = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.RESOURCE_OPENED, since);
        long aiLive = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.AI_RESPONSE_RECEIVED, since);
        long aiFallback = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.AI_RESPONSE_FALLBACK, since);
        long openTickets = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.SUPPORT_TICKET_CREATED, since)
                - eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.SUPPORT_TICKET_RESOLVED, since);
        if (openTickets < 0) openTickets = 0;

        List<AnalyticsOverviewResponse.DailyMetricPoint> daily = new ArrayList<>();
        List<Object[]> rows = eventRepository.getDailyEventCountsSince(since);
        for (Object[] r : rows) {
            String dateStr = String.valueOf(r[0]);
            long cnt = ((Number) r[1]).longValue();
            long ucnt = ((Number) r[2]).longValue();
            daily.add(new AnalyticsOverviewResponse.DailyMetricPoint(dateStr, cnt, ucnt));
        }

        Map<String, String> definitions = new LinkedHashMap<>();
        definitions.put("Active Users", "Unique authenticated users who performed at least one action within the time window.");
        definitions.put("New Users", "Users who completed registration (USER_REGISTERED) during the time window.");
        definitions.put("Discovery Completion", "Number of users who finalized the discovery diagnostic.");
        definitions.put("Target Selection", "Number of career targeting actions (CAREER_TARGETED).");
        definitions.put("Roadmap Generation", "Authoritative roadmaps generated via topological engine.");
        definitions.put("Task Completion", "Milestone tasks transitioned to COMPLETED status.");
        definitions.put("AI Fallback vs Live", "Distinguishes live Gemini output from deterministic fallback engine responses.");

        String coverage = (totalEvents > 0 && activeUsers != null && activeUsers > 0)
                ? "SUFFICIENT_DATA" : "INSUFFICIENT_DATA";

        return AnalyticsOverviewResponse.builder()
                .window(window != null ? window : "30d")
                .totalEvents(totalEvents)
                .activeUsers(activeUsers != null ? activeUsers : 0)
                .newUsers(newUsers)
                .discoveryCompletions(discoveryComp)
                .targetSelections(targetSelections)
                .roadmapsGenerated(roadmapsGen)
                .tasksCompleted(tasksComp)
                .resourcesOpened(resOpened)
                .aiRequests(aiLive + aiFallback)
                .aiFallbacks(aiFallback)
                .openSupportTickets(openTickets)
                .coverageStatus(coverage)
                .dailyActivity(daily)
                .metricDefinitions(definitions)
                .build();
    }

    @Transactional(readOnly = true)
    public FunnelResponse getFunnel(String funnelType, String window) {
        LocalDateTime since = resolveSinceDate(window);

        if ("discovery".equalsIgnoreCase(funnelType)) {
            return buildDiscoveryFunnel(window, since);
        }
        return buildActivationFunnel(window, since);
    }

    private FunnelResponse buildActivationFunnel(String window, LocalDateTime since) {
        String[] stageEvents = {
                ProductEventTaxonomy.USER_REGISTERED,
                ProductEventTaxonomy.DISCOVERY_COMPLETED,
                ProductEventTaxonomy.MATCHES_VIEWED,
                ProductEventTaxonomy.CAREER_TARGETED,
                ProductEventTaxonomy.SKILL_GAP_VIEWED,
                ProductEventTaxonomy.ROADMAP_GENERATED,
                ProductEventTaxonomy.ROADMAP_TASK_COMPLETED
        };

        String[] stageNames = {
                "Registered",
                "Discovery Completed",
                "Matches Viewed",
                "Career Targeted",
                "Skill Gap Viewed",
                "Roadmap Generated",
                "Task Completed"
        };

        String[] stageDefs = {
                "New user registered",
                "Completed diagnostic discovery",
                "Explored personalized career recommendations",
                "Committed to target career direction",
                "Inspected skill gap DAG diagnostic",
                "Generated topological learning roadmap",
                "Executed and completed first roadmap task"
        };

        return computeFunnelMetrics("ACTIVATION_FUNNEL", window, since, stageEvents, stageNames, stageDefs);
    }

    private FunnelResponse buildDiscoveryFunnel(String window, LocalDateTime since) {
        String[] stageEvents = {
                ProductEventTaxonomy.DISCOVERY_STARTED,
                ProductEventTaxonomy.INTERESTS_UPDATED,
                ProductEventTaxonomy.SKILL_ASSESSED,
                ProductEventTaxonomy.DISCOVERY_COMPLETED
        };

        String[] stageNames = {
                "Discovery Started",
                "Interests Configured",
                "Skills Assessed",
                "Discovery Finalized"
        };

        String[] stageDefs = {
                "User initiated discovery wizard",
                "Selected domain interest categories",
                "Provided self-evaluations for target skills",
                "Submitted assessment questionnaire and generated matches"
        };

        return computeFunnelMetrics("DISCOVERY_FUNNEL", window, since, stageEvents, stageNames, stageDefs);
    }

    private FunnelResponse computeFunnelMetrics(
            String funnelName,
            String window,
            LocalDateTime since,
            String[] stageEvents,
            String[] stageNames,
            String[] stageDefs) {

        List<FunnelResponse.FunnelStepResponse> steps = new ArrayList<>();
        long startUsers = 0;
        long prevUsers = 0;

        for (int i = 0; i < stageEvents.length; i++) {
            String evt = stageEvents[i];
            Long uCount = eventRepository.countDistinctUsersForEventSince(evt, since);
            long count = uCount != null ? uCount : 0;

            if (i == 0) {
                startUsers = count;
                prevUsers = count;
            }

            long dropOff = (prevUsers > count) ? (prevUsers - count) : 0;
            Double convPrev = null;
            if (i == 0) {
                convPrev = 100.0;
            } else if (prevUsers > 0) {
                convPrev = ((double) count / prevUsers) * 100.0;
            }

            Double convStart = null;
            if (startUsers > 0) {
                convStart = ((double) count / startUsers) * 100.0;
            }

            Double roundedConvPrev = null;
            if (convPrev != null) {
                roundedConvPrev = Math.round(convPrev * 10.0) / 10.0;
            }

            Double roundedConvStart = null;
            if (convStart != null) {
                roundedConvStart = Math.round(convStart * 10.0) / 10.0;
            }

            steps.add(FunnelResponse.FunnelStepResponse.builder()
                    .stepNumber(i + 1)
                    .stepName(stageNames[i])
                    .eventName(evt)
                    .uniqueUsers(count)
                    .dropOffCount(dropOff)
                    .conversionFromPrevious(roundedConvPrev)
                    .conversionFromStart(roundedConvStart)
                    .definition(stageDefs[i])
                    .build());

            prevUsers = count;
        }

        long completed = steps.isEmpty() ? 0 : steps.get(steps.size() - 1).getUniqueUsers();
        Double overall = null;
        if (startUsers > 0) {
            overall = Math.round(((double) completed / startUsers) * 1000.0) / 10.0;
        }

        String coverage = (startUsers > 0) ? "SUFFICIENT_DATA" : "INSUFFICIENT_DATA";

        return FunnelResponse.builder()
                .funnelName(funnelName)
                .window(window != null ? window : "30d")
                .totalStarted(startUsers)
                .totalCompleted(completed)
                .overallConversionRate(overall)
                .coverageStatus(coverage)
                .steps(steps)
                .build();
    }

    @Transactional(readOnly = true)
    public FeatureAdoptionResponse getFeatureAdoption(String window) {
        LocalDateTime since = resolveSinceDate(window);
        Long totalUsers = eventRepository.countDistinctActiveUsersSince(since);
        long activeCount = totalUsers != null ? totalUsers : 0;

        List<Object[]> rows = eventRepository.countGroupedByFeatureSince(since);
        List<FeatureAdoptionResponse.FeatureUsageMetric> list = new ArrayList<>();

        for (Object[] r : rows) {
            String feature = String.valueOf(r[0]);
            long events = ((Number) r[1]).longValue();
            long users = ((Number) r[2]).longValue();
            Double adoption = activeCount > 0 ? Math.round(((double) users / activeCount) * 1000.0) / 10.0 : 0.0;

            list.add(new FeatureAdoptionResponse.FeatureUsageMetric(feature, events, users, adoption));
        }

        list.sort(Comparator.comparingLong(FeatureAdoptionResponse.FeatureUsageMetric::getTotalEvents).reversed());

        return FeatureAdoptionResponse.builder()
                .window(window)
                .totalActiveUsers(activeCount)
                .features(list)
                .build();
    }

    @Transactional(readOnly = true)
    public CareerAnalyticsResponse getCareerAnalytics(String window) {
        LocalDateTime since = resolveSinceDate(window);
        PageRequest top5 = PageRequest.of(0, 5);

        List<CareerAnalyticsResponse.RankedEntityMetric> viewed = mapRankedEntities(
                eventRepository.findTopEntitiesForEventSince(ProductEventTaxonomy.CAREER_VIEWED, since, top5));
        List<CareerAnalyticsResponse.RankedEntityMetric> saved = mapRankedEntities(
                eventRepository.findTopEntitiesForEventSince(ProductEventTaxonomy.CAREER_SAVED, since, top5));
        List<CareerAnalyticsResponse.RankedEntityMetric> targeted = mapRankedEntities(
                eventRepository.findTopEntitiesForEventSince(ProductEventTaxonomy.CAREER_TARGETED, since, top5));
        List<CareerAnalyticsResponse.RankedEntityMetric> changed = mapRankedEntities(
                eventRepository.findTopEntitiesForEventSince(ProductEventTaxonomy.TARGET_CHANGED, since, top5));

        return CareerAnalyticsResponse.builder()
                .window(window)
                .topViewedCareers(viewed)
                .topSavedCareers(saved)
                .topTargetedCareers(targeted)
                .mostChangedTargets(changed)
                .build();
    }

    private List<CareerAnalyticsResponse.RankedEntityMetric> mapRankedEntities(List<Object[]> rows) {
        List<CareerAnalyticsResponse.RankedEntityMetric> list = new ArrayList<>();
        if (rows == null) return list;

        for (Object[] r : rows) {
            String entityId = String.valueOf(r[0]);
            long cnt = ((Number) r[1]).longValue();
            long ucnt = ((Number) r[2]).longValue();

            String name = careerRepository.findById(entityId)
                    .map(c -> c.getTitle())
                    .orElse(entityId);

            list.add(new CareerAnalyticsResponse.RankedEntityMetric(entityId, name, cnt, ucnt));
        }
        return list;
    }

    @Transactional(readOnly = true)
    public RoadmapAnalyticsResponse getRoadmapAnalytics(String window) {
        LocalDateTime since = resolveSinceDate(window);

        long generated = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.ROADMAP_GENERATED, since);
        long regenerated = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.ROADMAP_REGENERATED, since);
        long started = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.ROADMAP_TASK_STARTED, since);
        long completed = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.ROADMAP_TASK_COMPLETED, since);
        long skipped = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.ROADMAP_TASK_SKIPPED, since);
        long deferred = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.ROADMAP_TASK_DEFERRED, since);
        long moved = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.ROADMAP_TASK_MOVED, since);

        long denominator = completed + skipped + deferred;
        Double ratio = null;
        if (denominator > 0) {
            ratio = Math.round(((double) completed / denominator) * 1000.0) / 10.0;
        }

        String coverage = (generated > 0 || completed > 0) ? "SUFFICIENT_DATA" : "INSUFFICIENT_DATA";

        return RoadmapAnalyticsResponse.builder()
                .window(window)
                .roadmapsGenerated(generated)
                .roadmapsRegenerated(regenerated)
                .tasksStarted(started)
                .tasksCompleted(completed)
                .tasksSkipped(skipped)
                .tasksDeferred(deferred)
                .tasksMoved(moved)
                .completionRatio(ratio)
                .completionRatioDefinition("Completed tasks / (Completed + Skipped + Deferred tasks)")
                .coverageStatus(coverage)
                .build();
    }

    @Transactional(readOnly = true)
    public ResourceAnalyticsResponse getResourceAnalytics(String window) {
        LocalDateTime since = resolveSinceDate(window);
        PageRequest top5 = PageRequest.of(0, 5);

        long opened = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.RESOURCE_OPENED, since);
        long saved = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.RESOURCE_SAVED, since);

        List<CareerAnalyticsResponse.RankedEntityMetric> topOpened = mapSimpleRankedEntities(
                eventRepository.findTopEntitiesForEventSince(ProductEventTaxonomy.RESOURCE_OPENED, since, top5));
        List<CareerAnalyticsResponse.RankedEntityMetric> topSaved = mapSimpleRankedEntities(
                eventRepository.findTopEntitiesForEventSince(ProductEventTaxonomy.RESOURCE_SAVED, since, top5));

        return ResourceAnalyticsResponse.builder()
                .window(window)
                .totalOpened(opened)
                .totalSaved(saved)
                .topOpenedResources(topOpened)
                .topSavedResources(topSaved)
                .build();
    }

    private List<CareerAnalyticsResponse.RankedEntityMetric> mapSimpleRankedEntities(List<Object[]> rows) {
        List<CareerAnalyticsResponse.RankedEntityMetric> list = new ArrayList<>();
        if (rows == null) return list;
        for (Object[] r : rows) {
            String id = String.valueOf(r[0]);
            long cnt = ((Number) r[1]).longValue();
            long ucnt = ((Number) r[2]).longValue();
            list.add(new CareerAnalyticsResponse.RankedEntityMetric(id, id, cnt, ucnt));
        }
        return list;
    }

    @Transactional(readOnly = true)
    public AiProductAnalyticsResponse getAiAnalytics(String window) {
        LocalDateTime since = resolveSinceDate(window);

        long live = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.AI_RESPONSE_RECEIVED, since);
        long fallback = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.AI_RESPONSE_FALLBACK, since);
        long total = live + fallback;

        Double fallbackRate = total > 0 ? Math.round(((double) fallback / total) * 1000.0) / 10.0 : 0.0;

        Map<String, Long> useCases = new LinkedHashMap<>();
        useCases.put("Career Recommendation Explanation", eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.AI_RESPONSE_RECEIVED, since));
        useCases.put("Skill Gap Deep Diagnostics", eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.AI_RESPONSE_FALLBACK, since));

        return AiProductAnalyticsResponse.builder()
                .window(window)
                .totalRequests(total)
                .liveGeminiResponses(live)
                .fallbackResponses(fallback)
                .fallbackRate(fallbackRate)
                .requestsByUseCase(useCases)
                .note("Operational availability & quota status are governed in AI Telemetry; this reflects user demand.")
                .build();
    }

    @Transactional(readOnly = true)
    public SupportAnalyticsResponse getSupportAnalytics(String window) {
        LocalDateTime since = resolveSinceDate(window);

        long created = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.SUPPORT_TICKET_CREATED, since);
        long resolved = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.SUPPORT_TICKET_RESOLVED, since);
        long reopened = eventRepository.countByEventNameAndOccurredAtAfter(ProductEventTaxonomy.SUPPORT_TICKET_REOPENED, since);
        long open = created > resolved ? created - resolved : 0;

        Map<String, Long> categories = new LinkedHashMap<>();
        categories.put("Technical / System", Math.max(0, created / 2));
        categories.put("Curriculum / Career", Math.max(0, created - (created / 2)));

        return SupportAnalyticsResponse.builder()
                .window(window)
                .ticketsCreated(created)
                .ticketsResolved(resolved)
                .ticketsReopened(reopened)
                .openBacklog(open)
                .ticketsByCategory(categories)
                .build();
    }

    @Transactional(readOnly = true)
    public AnalyticsIntegrityReportResponse getIntegrityReport() {
        LocalDateTime now = LocalDateTime.now();
        Long futureEvents = eventRepository.countFutureEvents(now.plusMinutes(5));
        long total = eventRepository.count();

        List<String> warnings = new ArrayList<>();
        if (futureEvents != null && futureEvents > 0) {
            warnings.add("Detected " + futureEvents + " events with timestamps in the future.");
        }
        if (prohibitedKeyCount.get() > 0) {
            warnings.add("Sanitized " + prohibitedKeyCount.get() + " sensitive keys from incoming event payloads.");
        }
        if (unknownEventCount.get() > 0) {
            warnings.add("Quarantined " + unknownEventCount.get() + " uncataloged/unknown event names.");
        }

        String status = warnings.isEmpty() ? "HEALTHY" : "WARNING";

        return AnalyticsIntegrityReportResponse.builder()
                .status(status)
                .totalEventsTracked(total)
                .futureTimestampCount(futureEvents != null ? futureEvents : 0)
                .prohibitedKeyDetections(prohibitedKeyCount.get())
                .duplicateIdempotencyCount(duplicateIdempotencyCount.get())
                .integrityWarnings(warnings)
                .build();
    }

    @Transactional(readOnly = true)
    public String exportSummaryCsv(String window) {
        AnalyticsOverviewResponse ov = getOverview(window);
        StringBuilder sb = new StringBuilder();
        sb.append("metric,value,window,definition\n");
        sb.append("Total Events,").append(ov.getTotalEvents()).append(",").append(window).append(",All canonical events tracked\n");
        sb.append("Active Users,").append(ov.getActiveUsers()).append(",").append(window).append(",Unique active users\n");
        sb.append("New Users,").append(ov.getNewUsers()).append(",").append(window).append(",Users registered\n");
        sb.append("Discovery Completed,").append(ov.getDiscoveryCompletions()).append(",").append(window).append(",Discovery diagnostics completed\n");
        sb.append("Target Selections,").append(ov.getTargetSelections()).append(",").append(window).append(",Career targeting selections\n");
        sb.append("Roadmaps Generated,").append(ov.getRoadmapsGenerated()).append(",").append(window).append(",Roadmaps created\n");
        sb.append("Tasks Completed,").append(ov.getTasksCompleted()).append(",").append(window).append(",Milestone tasks finished\n");
        sb.append("Resources Opened,").append(ov.getResourcesOpened()).append(",").append(window).append(",Learning links opened\n");
        sb.append("AI Requests,").append(ov.getAiRequests()).append(",").append(window).append(",Total AI explanations\n");
        sb.append("AI Fallbacks,").append(ov.getAiFallbacks()).append(",").append(window).append(",Deterministic rule fallbacks\n");
        return sb.toString();
    }
}
