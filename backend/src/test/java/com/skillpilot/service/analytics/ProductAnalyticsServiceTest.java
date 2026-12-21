package com.skillpilot.service.analytics;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.analytics.ProductEventDto;
import com.skillpilot.entity.ProductEvent;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.ProductEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ProductAnalyticsServiceTest {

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
        analyticsService = new ProductAnalyticsService(eventRepository, careerRepository, privacySanitizer, objectMapper);
    }

    @Test
    void recordEvent_withAllowedEvent_savesAndReturnsEvent() {
        when(eventRepository.save(any(ProductEvent.class))).thenAnswer(i -> i.getArgument(0));

        Map<String, Object> props = Map.of("role", "STUDENT", "score", 85);
        ProductEvent event = analyticsService.recordEvent(
                ProductEventTaxonomy.USER_REGISTERED,
                "user-123",
                "BACKEND",
                "AUTH",
                "USER",
                "user-123",
                props,
                "idemp-1",
                "corr-1"
        );

        assertNotNull(event);
        assertEquals(ProductEventTaxonomy.USER_REGISTERED, event.getEventName());
        assertEquals("user-123", event.getUserId());
        assertEquals("BACKEND", event.getSource());
        assertEquals("AUTH", event.getFeature());
        assertEquals("idemp-1", event.getIdempotencyKey());

        verify(eventRepository).save(any(ProductEvent.class));
    }

    @Test
    void recordEvent_withUnknownEvent_rejectsAndReturnsNull() {
        ProductEvent event = analyticsService.recordEvent(
                "USER_GOT_PROMOTED_INVALID",
                "user-123",
                "FRONTEND",
                "GENERAL",
                null,
                null,
                null,
                null,
                null
        );

        assertNull(event);
        verify(eventRepository, never()).save(any());
    }

    @Test
    void recordEvent_withProhibitedProperties_sanitizesSensitiveKeys() {
        ArgumentCaptor<ProductEvent> captor = ArgumentCaptor.forClass(ProductEvent.class);
        when(eventRepository.save(captor.capture())).thenAnswer(i -> i.getArgument(0));

        Map<String, Object> props = new HashMap<>();
        props.put("role", "STUDENT");
        props.put("password", "SecretPassword123!");
        props.put("token", "jwt-token-string");
        props.put("ticket_body", "Sensitive description of issue");

        ProductEvent event = analyticsService.recordEvent(
                ProductEventTaxonomy.USER_REGISTERED,
                "user-123",
                "BACKEND",
                "AUTH",
                "USER",
                "user-123",
                props,
                null,
                null
        );

        assertNotNull(event);
        ProductEvent saved = captor.getValue();
        assertNotNull(saved.getPropertiesJson());
        assertFalse(saved.getPropertiesJson().contains("SecretPassword123!"));
        assertFalse(saved.getPropertiesJson().contains("jwt-token-string"));
        assertFalse(saved.getPropertiesJson().contains("Sensitive description of issue"));
        assertTrue(saved.getPropertiesJson().contains("STUDENT"));
    }

    @Test
    void recordEvent_withDuplicateIdempotencyKey_returnsExistingWithoutSaving() {
        when(eventRepository.existsByIdempotencyKey("dup-key")).thenReturn(true);
        ProductEvent existing = ProductEvent.builder()
                .id("existing-id")
                .eventName(ProductEventTaxonomy.ROADMAP_GENERATED)
                .idempotencyKey("dup-key")
                .build();
        when(eventRepository.findByIdempotencyKey("dup-key")).thenReturn(Optional.of(existing));

        ProductEvent result = analyticsService.recordEvent(
                ProductEventTaxonomy.ROADMAP_GENERATED,
                "user-123",
                "BACKEND",
                "ROADMAP",
                null,
                null,
                null,
                "dup-key",
                null
        );

        assertNotNull(result);
        assertEquals("existing-id", result.getId());
        verify(eventRepository, never()).save(any());
    }

    @Test
    void ingestFrontendEvents_ingestsAllowedEventsAndClampsFutureTimestamps() {
        ArgumentCaptor<ProductEvent> captor = ArgumentCaptor.forClass(ProductEvent.class);
        when(eventRepository.save(captor.capture())).thenAnswer(i -> i.getArgument(0));

        String farFuture = LocalDateTime.now().plusHours(2).toString();

        ProductEventDto dto = ProductEventDto.builder()
                .eventName(ProductEventTaxonomy.CAREER_VIEWED)
                .eventVersion(1)
                .source("FRONTEND")
                .feature("CAREERS")
                .entityType("CAREER")
                .entityId("career-1")
                .occurredAt(farFuture)
                .properties(Map.of("category", "TECH"))
                .build();

        int count = analyticsService.ingestFrontendEvents(List.of(dto), "auth-user-999");
        assertEquals(1, count);

        ProductEvent saved = captor.getValue();
        assertEquals("auth-user-999", saved.getUserId());
        assertEquals(ProductEventTaxonomy.CAREER_VIEWED, saved.getEventName());
        // Far future timestamp should have been clamped to server now
        assertTrue(saved.getOccurredAt().isBefore(LocalDateTime.now().plusMinutes(1)));
    }

    @Test
    void exportSummaryCsv_returnsValidCsvHeaderAndRows() {
        when(eventRepository.countByOccurredAtAfter(any())).thenReturn(150L);
        when(eventRepository.countDistinctActiveUsersSince(any())).thenReturn(25L);

        String csv = analyticsService.exportSummaryCsv("30d");
        assertNotNull(csv);
        assertTrue(csv.contains("metric,value"));
        assertTrue(csv.contains("Total Events,150"));
        assertTrue(csv.contains("Active Users,25"));
    }
}
