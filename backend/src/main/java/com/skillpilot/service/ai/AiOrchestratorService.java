package com.skillpilot.service.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.ai.*;
import com.skillpilot.entity.AIGenerationLog;
import com.skillpilot.entity.User;
import com.skillpilot.repository.AIGenerationLogRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.service.ai.provider.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiOrchestratorService {

    private final AiProvider aiProvider;
    private final AiContextBuilder contextBuilder;
    private final PromptTemplateRegistry promptRegistry;
    private final AiResponseValidator responseValidator;
    private final AiCacheService cacheService;
    private final FallbackExplanationService fallbackService;
    private final AIGenerationLogRepository logRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.skillpilot.service.analytics.ProductAnalyticsService analyticsService;

    // ==========================================
    // 1. CAREER MATCH EXPLANATION ("Explain this match")
    // ==========================================
    public AiStructuredResponse explainCareer(String userId, String careerId) {
        CareerExplanationContext ctx = contextBuilder.buildCareerExplanationContext(userId, careerId);
        String contextJson = serializeContext(ctx);
        String cacheKey = cacheService.computeFingerprint(userId, contextJson, "CAREER_EXPLANATION",
                PromptTemplateRegistry.VERSION_CAREER_EXPLANATION, aiProvider.getModel());

        AiStructuredResponse cached = cacheService.get(cacheKey);
        if (cached != null) {
            cached.setCached(true);
            cached.setLatencyMs(1L);
            return cached;
        }

        AiPrompt prompt = promptRegistry.buildCareerExplanationPrompt(ctx);
        AiProviderResponse providerResponse = aiProvider.generate(prompt);

        if (providerResponse.isSuccess()) {
            Optional<AiStructuredResponse> parsed = responseValidator.validateAndParse(
                    providerResponse.getRawText(),
                    providerResponse.getModel(),
                    PromptTemplateRegistry.VERSION_CAREER_EXPLANATION,
                    Set.of()
            );

            if (parsed.isPresent()) {
                AiStructuredResponse resp = parsed.get();
                resp.setCorrelationId(providerResponse.getCorrelationId());
                resp.setLatencyMs(providerResponse.getLatencyMs());
                resp.setSource("GEMINI");
                resp.setProviderStatus("CONNECTED");
                resp.setModel(providerResponse.getModel());
                cacheService.put(cacheKey, resp);
                saveLog(userId, ctx.getCareerId(), prompt.getUserPrompt(), providerResponse.getRawText(),
                        "SUCCESS", "GEMINI", PromptTemplateRegistry.VERSION_CAREER_EXPLANATION,
                        providerResponse.getModel(), "CAREER_EXPLANATION", providerResponse.getLatencyMs(),
                        null, providerResponse.getCorrelationId());
                return resp;
            }
        }

        // Controlled fallback
        AiStructuredResponse fallback = fallbackService.getCareerStructuredFallback(ctx);
        fallback.setCorrelationId(providerResponse.getCorrelationId());
        fallback.setLatencyMs(providerResponse.getLatencyMs());
        fallback.setSource("DETERMINISTIC_FALLBACK");
        fallback.setProviderStatus("FALLBACK");
        fallback.setModel(aiProvider.getModel());
        cacheService.put(cacheKey, fallback);
        saveLog(userId, ctx.getCareerId(), prompt.getUserPrompt(), "Fallback response generated",
                "FALLBACK", "DETERMINISTIC_FALLBACK", PromptTemplateRegistry.VERSION_CAREER_EXPLANATION,
                aiProvider.getModel(), "CAREER_EXPLANATION", providerResponse.getLatencyMs(),
                providerResponse.getErrorMessage(), providerResponse.getCorrelationId());
        return fallback;
    }

    // ==========================================
    // 2. SKILL GAP EXPLANATION ("Explain this gap")
    // ==========================================
    public AiStructuredResponse explainSkillGap(String userId, String careerId, String skillId) {
        SkillGapExplanationContext ctx = contextBuilder.buildSkillGapExplanationContext(userId, careerId, skillId);
        String contextJson = serializeContext(ctx);
        String cacheKey = cacheService.computeFingerprint(userId, contextJson, "SKILL_GAP_EXPLANATION",
                PromptTemplateRegistry.VERSION_SKILL_GAP_EXPLANATION, aiProvider.getModel());

        AiStructuredResponse cached = cacheService.get(cacheKey);
        if (cached != null) {
            cached.setCached(true);
            cached.setLatencyMs(1L);
            return cached;
        }

        AiPrompt prompt = promptRegistry.buildSkillGapExplanationPrompt(ctx);
        AiProviderResponse providerResponse = aiProvider.generate(prompt);

        if (providerResponse.isSuccess()) {
            Optional<AiStructuredResponse> parsed = responseValidator.validateAndParse(
                    providerResponse.getRawText(),
                    providerResponse.getModel(),
                    PromptTemplateRegistry.VERSION_SKILL_GAP_EXPLANATION,
                    Set.of()
            );

            if (parsed.isPresent()) {
                AiStructuredResponse resp = parsed.get();
                resp.setCorrelationId(providerResponse.getCorrelationId());
                resp.setLatencyMs(providerResponse.getLatencyMs());
                resp.setSource("GEMINI");
                resp.setProviderStatus("CONNECTED");
                resp.setModel(providerResponse.getModel());
                cacheService.put(cacheKey, resp);
                saveLog(userId, careerId, prompt.getUserPrompt(), providerResponse.getRawText(),
                        "SUCCESS", "GEMINI", PromptTemplateRegistry.VERSION_SKILL_GAP_EXPLANATION,
                        providerResponse.getModel(), "SKILL_GAP_EXPLANATION", providerResponse.getLatencyMs(),
                        null, providerResponse.getCorrelationId());
                return resp;
            }
        }

        AiStructuredResponse fallback = fallbackService.getSkillGapStructuredFallback(ctx);
        fallback.setCorrelationId(providerResponse.getCorrelationId());
        fallback.setLatencyMs(providerResponse.getLatencyMs());
        fallback.setSource("DETERMINISTIC_FALLBACK");
        fallback.setProviderStatus("FALLBACK");
        fallback.setModel(aiProvider.getModel());
        cacheService.put(cacheKey, fallback);
        saveLog(userId, careerId, prompt.getUserPrompt(), "Fallback response generated",
                "FALLBACK", "DETERMINISTIC_FALLBACK", PromptTemplateRegistry.VERSION_SKILL_GAP_EXPLANATION,
                aiProvider.getModel(), "SKILL_GAP_EXPLANATION", providerResponse.getLatencyMs(),
                providerResponse.getErrorMessage(), providerResponse.getCorrelationId());
        return fallback;
    }

    // ==========================================
    // 3. ROADMAP EXPLANATION ("Why is this my current focus?")
    // ==========================================
    public AiStructuredResponse explainRoadmap(String userId) {
        RoadmapExplanationContext ctx = contextBuilder.buildRoadmapExplanationContext(userId);
        String contextJson = serializeContext(ctx);
        String cacheKey = cacheService.computeFingerprint(userId, contextJson, "ROADMAP_EXPLANATION",
                PromptTemplateRegistry.VERSION_ROADMAP_EXPLANATION, aiProvider.getModel());

        AiStructuredResponse cached = cacheService.get(cacheKey);
        if (cached != null) {
            cached.setCached(true);
            cached.setLatencyMs(1L);
            return cached;
        }

        AiPrompt prompt = promptRegistry.buildRoadmapExplanationPrompt(ctx);
        AiProviderResponse providerResponse = aiProvider.generate(prompt);

        if (providerResponse.isSuccess()) {
            Optional<AiStructuredResponse> parsed = responseValidator.validateAndParse(
                    providerResponse.getRawText(),
                    providerResponse.getModel(),
                    PromptTemplateRegistry.VERSION_ROADMAP_EXPLANATION,
                    Set.of()
            );

            if (parsed.isPresent()) {
                AiStructuredResponse resp = parsed.get();
                resp.setCorrelationId(providerResponse.getCorrelationId());
                resp.setLatencyMs(providerResponse.getLatencyMs());
                resp.setSource("GEMINI");
                resp.setProviderStatus("CONNECTED");
                resp.setModel(providerResponse.getModel());
                cacheService.put(cacheKey, resp);
                saveLog(userId, null, prompt.getUserPrompt(), providerResponse.getRawText(),
                        "SUCCESS", "GEMINI", PromptTemplateRegistry.VERSION_ROADMAP_EXPLANATION,
                        providerResponse.getModel(), "ROADMAP_EXPLANATION", providerResponse.getLatencyMs(),
                        null, providerResponse.getCorrelationId());
                return resp;
            }
        }

        AiStructuredResponse fallback = fallbackService.getRoadmapStructuredFallback(ctx);
        fallback.setCorrelationId(providerResponse.getCorrelationId());
        fallback.setLatencyMs(providerResponse.getLatencyMs());
        fallback.setSource("DETERMINISTIC_FALLBACK");
        fallback.setProviderStatus("FALLBACK");
        fallback.setModel(aiProvider.getModel());
        cacheService.put(cacheKey, fallback);
        saveLog(userId, null, prompt.getUserPrompt(), "Fallback response generated",
                "FALLBACK", "DETERMINISTIC_FALLBACK", PromptTemplateRegistry.VERSION_ROADMAP_EXPLANATION,
                aiProvider.getModel(), "ROADMAP_EXPLANATION", providerResponse.getLatencyMs(),
                providerResponse.getErrorMessage(), providerResponse.getCorrelationId());
        return fallback;
    }

    // ==========================================
    // 4. MARKET EXPLANATION ("What does this market data mean?")
    // ==========================================
    public AiStructuredResponse explainMarket(String careerId, String geography) {
        MarketExplanationContext ctx = contextBuilder.buildMarketExplanationContext(careerId, geography);
        String contextJson = serializeContext(ctx);
        String cacheKey = cacheService.computeFingerprint("global", contextJson, "MARKET_EXPLANATION",
                PromptTemplateRegistry.VERSION_MARKET_EXPLANATION, aiProvider.getModel());

        AiStructuredResponse cached = cacheService.get(cacheKey);
        if (cached != null) {
            cached.setCached(true);
            cached.setLatencyMs(1L);
            return cached;
        }

        AiPrompt prompt = promptRegistry.buildMarketExplanationPrompt(ctx);
        AiProviderResponse providerResponse = aiProvider.generate(prompt);

        if (providerResponse.isSuccess()) {
            Optional<AiStructuredResponse> parsed = responseValidator.validateAndParse(
                    providerResponse.getRawText(),
                    providerResponse.getModel(),
                    PromptTemplateRegistry.VERSION_MARKET_EXPLANATION,
                    Set.of()
            );

            if (parsed.isPresent()) {
                AiStructuredResponse resp = parsed.get();
                resp.setCorrelationId(providerResponse.getCorrelationId());
                resp.setLatencyMs(providerResponse.getLatencyMs());
                resp.setSource("GEMINI");
                resp.setProviderStatus("CONNECTED");
                resp.setModel(providerResponse.getModel());
                cacheService.put(cacheKey, resp);
                saveLog(null, careerId, prompt.getUserPrompt(), providerResponse.getRawText(),
                        "SUCCESS", "GEMINI", PromptTemplateRegistry.VERSION_MARKET_EXPLANATION,
                        providerResponse.getModel(), "MARKET_EXPLANATION", providerResponse.getLatencyMs(),
                        null, providerResponse.getCorrelationId());
                return resp;
            }
        }

        AiStructuredResponse fallback = fallbackService.getMarketStructuredFallback(ctx);
        fallback.setCorrelationId(providerResponse.getCorrelationId());
        fallback.setLatencyMs(providerResponse.getLatencyMs());
        fallback.setSource("DETERMINISTIC_FALLBACK");
        fallback.setProviderStatus("FALLBACK");
        fallback.setModel(aiProvider.getModel());
        cacheService.put(cacheKey, fallback);
        saveLog(null, careerId, prompt.getUserPrompt(), "Fallback response generated",
                "FALLBACK", "DETERMINISTIC_FALLBACK", PromptTemplateRegistry.VERSION_MARKET_EXPLANATION,
                aiProvider.getModel(), "MARKET_EXPLANATION", providerResponse.getLatencyMs(),
                providerResponse.getErrorMessage(), providerResponse.getCorrelationId());
        return fallback;
    }

    // ==========================================
    // 5. RESOURCE GUIDANCE ("Which resource should I start with?")
    // ==========================================
    public AiStructuredResponse guideResources(String userId, String taskId, String skillId) {
        ResourceGuidanceContext ctx = contextBuilder.buildResourceGuidanceContext(userId, taskId, skillId);
        String contextJson = serializeContext(ctx);
        String cacheKey = cacheService.computeFingerprint(userId, contextJson, "RESOURCE_GUIDANCE",
                PromptTemplateRegistry.VERSION_RESOURCE_GUIDANCE, aiProvider.getModel());

        AiStructuredResponse cached = cacheService.get(cacheKey);
        if (cached != null) {
            cached.setCached(true);
            cached.setLatencyMs(1L);
            return cached;
        }

        Set<String> allowedUrls = new HashSet<>();
        if (ctx.getAvailableResources() != null) {
            ctx.getAvailableResources().forEach(r -> {
                if (r.getUrl() != null) allowedUrls.add(r.getUrl());
            });
        }

        AiPrompt prompt = promptRegistry.buildResourceGuidancePrompt(ctx);
        AiProviderResponse providerResponse = aiProvider.generate(prompt);

        if (providerResponse.isSuccess()) {
            Optional<AiStructuredResponse> parsed = responseValidator.validateAndParse(
                    providerResponse.getRawText(),
                    providerResponse.getModel(),
                    PromptTemplateRegistry.VERSION_RESOURCE_GUIDANCE,
                    allowedUrls
            );

            if (parsed.isPresent()) {
                AiStructuredResponse resp = parsed.get();
                resp.setCorrelationId(providerResponse.getCorrelationId());
                resp.setLatencyMs(providerResponse.getLatencyMs());
                resp.setSource("GEMINI");
                resp.setProviderStatus("CONNECTED");
                resp.setModel(providerResponse.getModel());
                cacheService.put(cacheKey, resp);
                saveLog(userId, null, prompt.getUserPrompt(), providerResponse.getRawText(),
                        "SUCCESS", "GEMINI", PromptTemplateRegistry.VERSION_RESOURCE_GUIDANCE,
                        providerResponse.getModel(), "RESOURCE_GUIDANCE", providerResponse.getLatencyMs(),
                        null, providerResponse.getCorrelationId());
                return resp;
            }
        }

        AiStructuredResponse fallback = fallbackService.getResourceStructuredFallback(ctx);
        fallback.setCorrelationId(providerResponse.getCorrelationId());
        fallback.setLatencyMs(providerResponse.getLatencyMs());
        fallback.setSource("DETERMINISTIC_FALLBACK");
        fallback.setProviderStatus("FALLBACK");
        fallback.setModel(aiProvider.getModel());
        cacheService.put(cacheKey, fallback);
        saveLog(userId, null, prompt.getUserPrompt(), "Fallback response generated",
                "FALLBACK", "DETERMINISTIC_FALLBACK", PromptTemplateRegistry.VERSION_RESOURCE_GUIDANCE,
                aiProvider.getModel(), "RESOURCE_GUIDANCE", providerResponse.getLatencyMs(),
                providerResponse.getErrorMessage(), providerResponse.getCorrelationId());
        return fallback;
    }

    // ==========================================
    // 6. GENERAL CAREER ASSISTANT ("Ask SkillPilot")
    // ==========================================
    public AiStructuredResponse askAssistant(String userId, String question, List<CareerAssistantContext.ChatMessage> history) {
        CareerAssistantContext ctx = contextBuilder.buildCareerAssistantContext(userId, question, history);
        AiPrompt prompt = promptRegistry.buildCareerAssistantPrompt(ctx);
        AiProviderResponse providerResponse = aiProvider.generate(prompt);

        if (providerResponse.isSuccess()) {
            Optional<AiStructuredResponse> parsed = responseValidator.validateAndParse(
                    providerResponse.getRawText(),
                    providerResponse.getModel(),
                    PromptTemplateRegistry.VERSION_CAREER_ASSISTANT,
                    Set.of()
            );

            if (parsed.isPresent()) {
                AiStructuredResponse resp = parsed.get();
                resp.setCorrelationId(providerResponse.getCorrelationId());
                resp.setLatencyMs(providerResponse.getLatencyMs());
                resp.setSource("GEMINI");
                resp.setProviderStatus("CONNECTED");
                resp.setModel(providerResponse.getModel());
                saveLog(userId, null, prompt.getUserPrompt(), providerResponse.getRawText(),
                        "SUCCESS", "GEMINI", PromptTemplateRegistry.VERSION_CAREER_ASSISTANT,
                        providerResponse.getModel(), "CAREER_ASSISTANT", providerResponse.getLatencyMs(),
                        null, providerResponse.getCorrelationId());
                return resp;
            }
        }

        AiStructuredResponse fallback = fallbackService.getAssistantStructuredFallback(ctx);
        fallback.setCorrelationId(providerResponse.getCorrelationId());
        fallback.setLatencyMs(providerResponse.getLatencyMs());
        fallback.setSource("DETERMINISTIC_FALLBACK");
        fallback.setProviderStatus("FALLBACK");
        fallback.setModel(aiProvider.getModel());
        saveLog(userId, null, prompt.getUserPrompt(), "Fallback response generated",
                "FALLBACK", "DETERMINISTIC_FALLBACK", PromptTemplateRegistry.VERSION_CAREER_ASSISTANT,
                aiProvider.getModel(), "CAREER_ASSISTANT", providerResponse.getLatencyMs(),
                providerResponse.getErrorMessage(), providerResponse.getCorrelationId());
        return fallback;
    }

    // ==========================================
    // 7. ADMIN AI CONTROL & TELEMETRY
    // ==========================================
    public AiTelemetryStatusResponse getAdminAiStatus() {
        AiHealthReport health = aiProvider.checkHealth();
        long totalRequests = logRepository.count();
        long successful = logRepository.countByStatus("SUCCESS");
        long fallbackCount = logRepository.countByStatus("FALLBACK");
        Double avgLatency = logRepository.findAverageLatencyMs();

        LocalDateTime lastSuccess = logRepository.findFirstByStatusOrderByCreatedAtDesc("SUCCESS")
                .map(AIGenerationLog::getCreatedAt).orElse(null);

        Optional<AIGenerationLog> lastLog = logRepository.findFirstByOrderByCreatedAtDesc();
        LocalDateTime lastReq = lastLog.map(AIGenerationLog::getCreatedAt).orElse(null);
        String lastError = lastLog.map(AIGenerationLog::getErrorMessage).orElse(null);

        return AiTelemetryStatusResponse.builder()
                .status(health.getStatus())
                .connectionStatus(health.getConnectionStatus())
                .fallbackStatus("AVAILABLE")
                .currentResponseSource(health.getCurrentResponseSource())
                .provider(aiProvider.getProviderName())
                .configuredModel(aiProvider.getModel())
                .enabled(aiProvider.isEnabled())
                .apiKeyPresent(health.isApiKeyPresent())
                .apiKeyLength(health.getApiKeyLength())
                .apiKeyStatus(health.isApiKeyPresent() ? "CONFIGURED (" + health.getApiKeyLength() + " chars)" : "NOT_CONFIGURED")
                .timeoutMs(15000)
                .temperature(0.1)
                .maxOutputTokens(1500)
                .cacheTtlMinutes(60)
                .supportedPromptVersions(promptRegistry.getSupportedVersions())
                .totalRequests(totalRequests)
                .successfulRequests(successful)
                .failureRequests(fallbackCount)
                .averageLatencyMs(avgLatency != null ? Math.round(avgLatency * 10.0) / 10.0 : 0.0)
                .lastSuccessfulRequest(lastSuccess)
                .lastErrorMessage(lastError != null ? lastError : health.getMessage())
                .lastRequestTime(lastReq != null ? lastReq : LocalDateTime.now())
                .lastProviderTest(health.getTimestamp())
                .lastProviderError(health.getMessage())
                .build();
    }

    public AiHealthReport testAdminAiConnection() {
        return aiProvider.checkHealth();
    }

    public void setAiEnabled(boolean enabled) {
        aiProvider.setEnabled(enabled);
        log.info("Admin updated AI enabled status to: {}", enabled);
    }

    public void setAiModel(String model) {
        aiProvider.setModel(model);
        log.info("Admin updated AI configured model to: {}", model);
    }

    private String serializeContext(Object context) {
        try {
            return objectMapper.writeValueAsString(context);
        } catch (Exception e) {
            return String.valueOf(context.hashCode());
        }
    }

    private void saveLog(String userId, String careerId, String prompt, String responseText,
                         String status, String source, String promptVersion, String model,
                         String contextType, long latencyMs, String errorMessage, String correlationId) {
        try {
            User user = (userId != null && !userId.isBlank()) ? userRepository.findById(userId).orElse(null) : null;
            AIGenerationLog entry = AIGenerationLog.builder()
                    .id(UUID.randomUUID().toString())
                    .user(user)
                    .careerId(careerId)
                    .promptText(prompt != null && prompt.length() > 2000 ? prompt.substring(0, 2000) + "...[truncated]" : prompt)
                    .responseText(responseText != null && responseText.length() > 2000 ? responseText.substring(0, 2000) + "...[truncated]" : responseText)
                    .status(status)
                    .source(source)
                    .promptVersion(promptVersion)
                    .model(model)
                    .contextType(contextType)
                    .latencyMs(latencyMs)
                    .errorMessage(errorMessage)
                    .tokenUsage(null)
                    .correlationId(correlationId)
                    .build();
            logRepository.save(entry);

            if (analyticsService != null) {
                try {
                    String eventName = "SUCCESS".equalsIgnoreCase(status)
                            ? com.skillpilot.service.analytics.ProductEventTaxonomy.AI_RESPONSE_RECEIVED
                            : com.skillpilot.service.analytics.ProductEventTaxonomy.AI_RESPONSE_FALLBACK;
                    Map<String, Object> props = new HashMap<>();
                    props.put("useCase", contextType);
                    props.put("source", source);
                    props.put("model", model);
                    props.put("promptVersion", promptVersion);
                    props.put("latencyMs", latencyMs);
                    if (careerId != null) props.put("careerId", careerId);
                    analyticsService.recordEvent(
                            eventName,
                            userId,
                            "BACKEND",
                            "AI",
                            "CAREER",
                            careerId,
                            props,
                            null,
                            correlationId
                    );
                } catch (Exception ex) {
                    // Analytics logging failure must never affect core AI response delivery
                }
            }
        } catch (Exception e) {
            log.warn("Failed to persist AI generation log: {}", e.getMessage());
        }
    }
}
