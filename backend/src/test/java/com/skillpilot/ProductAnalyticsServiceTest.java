package com.skillpilot;

import com.skillpilot.dto.analytics.*;
import com.skillpilot.entity.ProductEvent;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.ProductEventRepository;
import com.skillpilot.service.analytics.PrivacySanitizer;
import com.skillpilot.service.analytics.ProductAnalyticsService;
import com.skillpilot.service.analytics.ProductEventTaxonomy;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductAnalyticsServiceTest {

    @Mock
    private ProductEventRepository eventRepository;

    @Mock
    private CareerRepository careerRepository;

    private PrivacySanitizer privacySanitizer;
    private ObjectMapper objectMapper;
    private ProductAnalyticsService analyticsService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        privacySanitizer = new PrivacySanitizer(objectMapper);
        analyticsService = new ProductAnalyticsService(
                eventRepository,
                careerRepository,
                privacySanitizer,
                objectMapper
        );
    }

    @Test
    @DisplayName("Should successfully record canonical event with valid properties")
    void testRecordCanonicalEvent() {
        when(eventRepository.save(any(ProductEvent.class))).thenAnswer(i -> i.getArgument(0));

        Map<String, Object> props = new HashMap<>();
        props.put("targetTitle", "Full Stack Developer");
        props.put("confidenceScore", 92);

        analyticsService.recordEvent(
                ProductEventTaxonomy.CAREER_TARGETED,
                "user-123",
                "FRONTEND",
                "CAREER_TARGETING",
                "CAREER",
                "car-fullstack",
                props,
                "idem-key-1",
                "corr-101"
        );

        ArgumentCaptor<ProductEvent> captor = ArgumentCaptor.forClass(ProductEvent.class);
        verify(eventRepository).save(captor.capture());

        ProductEvent saved = captor.getValue();
        assertEquals(ProductEventTaxonomy.CAREER_TARGETED, saved.getEventName());
        assertEquals("user-123", saved.getUserId());
        assertEquals("CAREER", saved.getEntityType());
        assertEquals("car-fullstack", saved.getEntityId());
        assertNotNull(saved.getPropertiesJson());
        assertTrue(saved.getPropertiesJson().contains("Full Stack Developer"));
    }

    @Test
    @DisplayName("Should quarantine and refuse uncataloged event names")
    void testRejectUncatalogedEvent() {
        analyticsService.recordEvent(
                "ARBITRARY_UNKNOWN_EVENT",
                "user-1",
                "FRONTEND",
                "TEST",
                null,
                null,
                Map.of("foo", "bar"),
                null,
                null
        );

        verify(eventRepository, never()).save(any(ProductEvent.class));
    }

    @Test
    @DisplayName("Should scrub prohibited sensitive keys from properties")
    void testScrubSensitiveKeys() {
        when(eventRepository.save(any(ProductEvent.class))).thenAnswer(i -> i.getArgument(0));

        Map<String, Object> leakyProps = new HashMap<>();
        leakyProps.put("password", "secret123");
        leakyProps.put("token", "jwt.token.val");
        leakyProps.put("prompt", "What is Java?");
        leakyProps.put("ticket_body", "My private support issue");
        leakyProps.put("allowedKey", "safeValue");

        analyticsService.recordEvent(
                ProductEventTaxonomy.ROADMAP_TASK_COMPLETED,
                "user-1",
                "FRONTEND",
                "ROADMAP",
                "TASK",
                "task-1",
                leakyProps,
                null,
                null
        );

        ArgumentCaptor<ProductEvent> captor = ArgumentCaptor.forClass(ProductEvent.class);
        verify(eventRepository).save(captor.capture());

        String json = captor.getValue().getPropertiesJson();
        assertFalse(json.contains("secret123"));
        assertFalse(json.contains("jwt.token.val"));
        assertFalse(json.contains("What is Java?"));
        assertFalse(json.contains("My private support issue"));
        assertTrue(json.contains("safeValue"));
    }

    @Test
    @DisplayName("Should clamp future timestamps to server now")
    void testClampFutureTimestamp() {
        when(eventRepository.save(any(ProductEvent.class))).thenAnswer(i -> i.getArgument(0));

        String futureTime = Instant.now().plus(5, ChronoUnit.HOURS).toString();

        ProductEventDto dto = ProductEventDto.builder()
                .eventName(ProductEventTaxonomy.PAGE_VIEWED)
                .feature("NAV")
                .occurredAt(futureTime)
                .build();

        analyticsService.ingestFrontendEvents(Collections.singletonList(dto), "user-1");

        ArgumentCaptor<ProductEvent> captor = ArgumentCaptor.forClass(ProductEvent.class);
        verify(eventRepository).save(captor.capture());

        ProductEvent saved = captor.getValue();
        assertTrue(saved.getOccurredAt().isBefore(LocalDateTime.now().plusMinutes(1)));
    }

    @Test
    @DisplayName("Should deduplicate events with existing idempotency key")
    void testIdempotentDeduplication() {
        when(eventRepository.existsByIdempotencyKey("dup-key-1")).thenReturn(true);

        ProductEventDto dto = ProductEventDto.builder()
                .eventName(ProductEventTaxonomy.PAGE_VIEWED)
                .idempotencyKey("dup-key-1")
                .build();

        int ingested = analyticsService.ingestFrontendEvents(Collections.singletonList(dto), "user-1");

        assertEquals(0, ingested);
        verify(eventRepository, never()).save(any(ProductEvent.class));
    }

    @Test
    @DisplayName("Should compute activation funnel with proper conversion and insufficient data checks")
    void testComputeActivationFunnel() {
        when(eventRepository.countDistinctUsersForEventSince(eq(ProductEventTaxonomy.USER_REGISTERED), any()))
                .thenReturn(100L);
        when(eventRepository.countDistinctUsersForEventSince(eq(ProductEventTaxonomy.DISCOVERY_COMPLETED), any()))
                .thenReturn(60L);
        when(eventRepository.countDistinctUsersForEventSince(eq(ProductEventTaxonomy.MATCHES_VIEWED), any()))
                .thenReturn(50L);
        when(eventRepository.countDistinctUsersForEventSince(eq(ProductEventTaxonomy.CAREER_TARGETED), any()))
                .thenReturn(30L);
        when(eventRepository.countDistinctUsersForEventSince(eq(ProductEventTaxonomy.SKILL_GAP_VIEWED), any()))
                .thenReturn(25L);
        when(eventRepository.countDistinctUsersForEventSince(eq(ProductEventTaxonomy.ROADMAP_GENERATED), any()))
                .thenReturn(20L);
        when(eventRepository.countDistinctUsersForEventSince(eq(ProductEventTaxonomy.ROADMAP_TASK_COMPLETED), any()))
                .thenReturn(10L);

        FunnelResponse funnel = analyticsService.getFunnel("activation", "30d");

        assertNotNull(funnel);
        assertEquals("ACTIVATION_FUNNEL", funnel.getFunnelName());
        assertEquals(100L, funnel.getTotalStarted());
        assertEquals(10L, funnel.getTotalCompleted());
        assertEquals(10.0, funnel.getOverallConversionRate());
        assertEquals("SUFFICIENT_DATA", funnel.getCoverageStatus());
        assertEquals(7, funnel.getSteps().size());

        // Step 1
        FunnelResponse.FunnelStepResponse step1 = funnel.getSteps().get(0);
        assertEquals(100L, step1.getUniqueUsers());
        assertEquals(100.0, step1.getConversionFromPrevious());

        // Step 2
        FunnelResponse.FunnelStepResponse step2 = funnel.getSteps().get(1);
        assertEquals(60L, step2.getUniqueUsers());
        assertEquals(60.0, step2.getConversionFromPrevious());
        assertEquals(40L, step2.getDropOffCount());
    }

    @Test
    @DisplayName("Should mark funnel as INSUFFICIENT_DATA when sample is empty")
    void testEmptyFunnelInsufficientData() {
        when(eventRepository.countDistinctUsersForEventSince(anyString(), any()))
                .thenReturn(0L);

        FunnelResponse funnel = analyticsService.getFunnel("activation", "30d");

        assertNotNull(funnel);
        assertEquals("INSUFFICIENT_DATA", funnel.getCoverageStatus());
        assertNull(funnel.getOverallConversionRate());
    }

    @Test
    @DisplayName("Should compute feature adoption metrics against active user base")
    void testComputeFeatureAdoption() {
        when(eventRepository.countDistinctActiveUsersSince(any())).thenReturn(50L);

        List<Object[]> rows = new ArrayList<>();
        rows.add(new Object[]{"ROADMAP", 250L, 25L});
        rows.add(new Object[]{"CAREERS", 120L, 10L});
        when(eventRepository.countGroupedByFeatureSince(any())).thenReturn(rows);

        FeatureAdoptionResponse resp = analyticsService.getFeatureAdoption("30d");

        assertNotNull(resp);
        assertEquals(50L, resp.getTotalActiveUsers());
        assertEquals(2, resp.getFeatures().size());

        FeatureAdoptionResponse.FeatureUsageMetric feat1 = resp.getFeatures().get(0);
        assertEquals("ROADMAP", feat1.getFeature());
        assertEquals(250L, feat1.getTotalEvents());
        assertEquals(25L, feat1.getUniqueUsers());
        assertEquals(50.0, feat1.getAdoptionPercentage()); // 25 / 50 * 100 = 50.0%
    }
}
