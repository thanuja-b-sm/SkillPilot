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
    private final com.skillpilot.config.GeminiProperties geminiProperties;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AiProviderChain providerChain;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AiRuntimeConfigurationService runtimeConfigurationService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.skillpilot.service.analytics.ProductAnalyticsService analyticsService;

    private boolean isGlobalAiEnabled() {
        return runtimeConfigurationService == null || runtimeConfigurationService.isGlobalAiEnabled();
    }

    private String activeProviderId() {
        if (!isGlobalAiEnabled()) {
            return "DETERMINISTIC_FALLBACK";
        }
        if (providerChain != null && !providerChain.getOrderedEligibleProviders().isEmpty()) {
            return providerChain.getOrderedEligibleProviders().get(0).getProviderId();
        }
        if (providerChain != null) {
            return "DETERMINISTIC_FALLBACK";
        }
        return aiProvider.getProviderId();
    }

    private AiStructuredResponse executeWithChain(
            AiPrompt prompt,
            String promptVersion,
            Set<String> allowedUrls,
            String userId,
            String careerId,
            String contextType) {
        if (!isGlobalAiEnabled()) {
            log.debug("Global AI master switch is OFF; skipping all LLM providers for {}", contextType);
            return null;
        }
        List<AiProvider> candidates = (providerChain != null)
                ? providerChain.getOrderedEligibleProviders()
                : List.of(aiProvider);
        if (candidates.isEmpty()) {
            return null;
        }

        if (runtimeConfigurationService != null) {
            runtimeConfigurationService.onRequestStart();
        }
        try {
            for (AiProvider candidate : candidates) {
                String candidateId = candidate.getProviderId();
                AiProviderResponse pr = candidate.generate(prompt);
                if (pr != null && pr.isSuccess()) {
                    Optional<AiStructuredResponse> parsed = responseValidator.validateAndParse(
                            pr.getRawText(), pr.getModel(), promptVersion, allowedUrls, candidateId);
                    if (parsed.isPresent()) {
                        AiStructuredResponse resp = parsed.get();
                        resp.setCorrelationId(pr.getCorrelationId());
                        resp.setLatencyMs(pr.getLatencyMs());
                        resp.setSource(candidateId);
                        resp.setProviderStatus("CONNECTED");
                        resp.setModel(pr.getModel());
                        saveLog(userId, careerId, prompt.getUserPrompt(), pr.getRawText(),
                                "SUCCESS", candidateId, promptVersion, pr.getModel(),
                                contextType, pr.getLatencyMs(), null, pr.getCorrelationId());
                        return resp;
                    }
                    log.warn("Provider {} returned output rejected by validator for {}; trying next provider", candidateId, contextType);
                } else {
                    String reason = pr != null ? pr.getErrorMessage() : "null response";
                    log.warn("Provider {} failed for {}: {}; trying next provider", candidateId, contextType, reason);
                }
            }
            return null;
        } finally {
            if (runtimeConfigurationService != null) {
                runtimeConfigurationService.onRequestEnd();
            }
        }
    }

    // ==========================================
    // 1. CAREER MATCH EXPLANATION ("Explain this match")
    // ==========================================
    public AiStructuredResponse explainCareer(String userId, String careerId) {
        String providerId = activeProviderId();
        CareerExplanationContext ctx = contextBuilder.buildCareerExplanationContext(userId, careerId);
        String contextJson = serializeContext(ctx);
        String cacheKey = cacheService.computeFingerprint(userId, contextJson, "CAREER_EXPLANATION",
                PromptTemplateRegistry.VERSION_CAREER_EXPLANATION, providerId, aiProvider.getModel());

        AiStructuredResponse cached = cacheService.get(cacheKey);
        if (cached != null) {
            cached.setCached(true);
            cached.setLatencyMs(1L);
            return cached;
        }

        AiPrompt prompt = promptRegistry.buildCareerExplanationPrompt(ctx);
        AiStructuredResponse chainResp = executeWithChain(
                prompt, PromptTemplateRegistry.VERSION_CAREER_EXPLANATION,
                Set.of(), userId, ctx.getCareerId(), "CAREER_EXPLANATION");
        if (chainResp != null) {
            cacheService.put(cacheKey, chainResp);
            return chainResp;
        }

        // Controlled fallback
        AiStructuredResponse fallback = fallbackService.getCareerStructuredFallback(ctx);
        fallback.setSource("DETERMINISTIC_FALLBACK");
        fallback.setProviderStatus("FALLBACK");
        fallback.setModel(null);
        cacheService.put(cacheKey, fallback);
        saveLog(userId, ctx.getCareerId(), prompt.getUserPrompt(), "Fallback response generated",
                "FALLBACK", "DETERMINISTIC_FALLBACK", PromptTemplateRegistry.VERSION_CAREER_EXPLANATION,
                "deterministic-rules-v1", "CAREER_EXPLANATION", 0L,
                "All eligible AI providers failed or rejected", null);
        return fallback;
    }

    // ==========================================
    // 2. SKILL GAP EXPLANATION ("Explain this gap")
    // ==========================================
    public AiStructuredResponse explainSkillGap(String userId, String careerId, String skillId) {
        String providerId = activeProviderId();
        SkillGapExplanationContext ctx = contextBuilder.buildSkillGapExplanationContext(userId, careerId, skillId);
        String contextJson = serializeContext(ctx);
        String cacheKey = cacheService.computeFingerprint(userId, contextJson, "SKILL_GAP_EXPLANATION",
                PromptTemplateRegistry.VERSION_SKILL_GAP_EXPLANATION, providerId, aiProvider.getModel());

        AiStructuredResponse cached = cacheService.get(cacheKey);
        if (cached != null) {
            cached.setCached(true);
            cached.setLatencyMs(1L);
            return cached;
        }

        AiPrompt prompt = promptRegistry.buildSkillGapExplanationPrompt(ctx);
        AiStructuredResponse chainResp = executeWithChain(
                prompt, PromptTemplateRegistry.VERSION_SKILL_GAP_EXPLANATION,
                Set.of(), userId, careerId, "SKILL_GAP_EXPLANATION");
        if (chainResp != null) {
            cacheService.put(cacheKey, chainResp);
            return chainResp;
        }

        AiStructuredResponse fallback = fallbackService.getSkillGapStructuredFallback(ctx);
        fallback.setSource("DETERMINISTIC_FALLBACK");
        fallback.setProviderStatus("FALLBACK");
        fallback.setModel(null);
        cacheService.put(cacheKey, fallback);
        saveLog(userId, careerId, prompt.getUserPrompt(), "Fallback response generated",
                "FALLBACK", "DETERMINISTIC_FALLBACK", PromptTemplateRegistry.VERSION_SKILL_GAP_EXPLANATION,
                "deterministic-rules-v1", "SKILL_GAP_EXPLANATION", 0L,
                "All eligible AI providers failed or rejected", null);
        return fallback;
    }

    // ==========================================
    // 3. ROADMAP EXPLANATION ("Why is this my current focus?")
    // ==========================================
    public AiStructuredResponse explainRoadmap(String userId) {
        String providerId = activeProviderId();
        RoadmapExplanationContext ctx = contextBuilder.buildRoadmapExplanationContext(userId);
        String contextJson = serializeContext(ctx);
        String cacheKey = cacheService.computeFingerprint(userId, contextJson, "ROADMAP_EXPLANATION",
                PromptTemplateRegistry.VERSION_ROADMAP_EXPLANATION, providerId, aiProvider.getModel());

        AiStructuredResponse cached = cacheService.get(cacheKey);
        if (cached != null) {
            cached.setCached(true);
            cached.setLatencyMs(1L);
            return cached;
        }

        AiPrompt prompt = promptRegistry.buildRoadmapExplanationPrompt(ctx);
        AiStructuredResponse chainResp = executeWithChain(
                prompt, PromptTemplateRegistry.VERSION_ROADMAP_EXPLANATION,
                Set.of(), userId, null, "ROADMAP_EXPLANATION");
        if (chainResp != null) {
            cacheService.put(cacheKey, chainResp);
            return chainResp;
        }

        AiStructuredResponse fallback = fallbackService.getRoadmapStructuredFallback(ctx);
        fallback.setSource("DETERMINISTIC_FALLBACK");
        fallback.setProviderStatus("FALLBACK");
        fallback.setModel(null);
        cacheService.put(cacheKey, fallback);
        saveLog(userId, null, prompt.getUserPrompt(), "Fallback response generated",
                "FALLBACK", "DETERMINISTIC_FALLBACK", PromptTemplateRegistry.VERSION_ROADMAP_EXPLANATION,
                "deterministic-rules-v1", "ROADMAP_EXPLANATION", 0L,
                "All eligible AI providers failed or rejected", null);
        return fallback;
    }

    // ==========================================
    // 4. MARKET EXPLANATION ("What does this market data mean?")
    // ==========================================
    public AiStructuredResponse explainMarket(String careerId, String geography) {
        String providerId = activeProviderId();
        MarketExplanationContext ctx = contextBuilder.buildMarketExplanationContext(careerId, geography);
        String contextJson = serializeContext(ctx);
        String cacheKey = cacheService.computeFingerprint("global", contextJson, "MARKET_EXPLANATION",
                PromptTemplateRegistry.VERSION_MARKET_EXPLANATION, providerId, aiProvider.getModel());

        AiStructuredResponse cached = cacheService.get(cacheKey);
        if (cached != null) {
            cached.setCached(true);
            cached.setLatencyMs(1L);
            return cached;
        }

        AiPrompt prompt = promptRegistry.buildMarketExplanationPrompt(ctx);
        AiStructuredResponse chainResp = executeWithChain(
                prompt, PromptTemplateRegistry.VERSION_MARKET_EXPLANATION,
                Set.of(), null, careerId, "MARKET_EXPLANATION");
        if (chainResp != null) {
            cacheService.put(cacheKey, chainResp);
            return chainResp;
        }

        AiStructuredResponse fallback = fallbackService.getMarketStructuredFallback(ctx);
        fallback.setSource("DETERMINISTIC_FALLBACK");
        fallback.setProviderStatus("FALLBACK");
        fallback.setModel(null);
        cacheService.put(cacheKey, fallback);
        saveLog(null, careerId, prompt.getUserPrompt(), "Fallback response generated",
                "FALLBACK", "DETERMINISTIC_FALLBACK", PromptTemplateRegistry.VERSION_MARKET_EXPLANATION,
                "deterministic-rules-v1", "MARKET_EXPLANATION", 0L,
                "All eligible AI providers failed or rejected", null);
        return fallback;
    }

    // ==========================================
    // 5. RESOURCE GUIDANCE ("Which resource should I start with?")
    // ==========================================
    public AiStructuredResponse guideResources(String userId, String taskId, String skillId) {
        String providerId = activeProviderId();
        ResourceGuidanceContext ctx = contextBuilder.buildResourceGuidanceContext(userId, taskId, skillId);
        String contextJson = serializeContext(ctx);
        String cacheKey = cacheService.computeFingerprint(userId, contextJson, "RESOURCE_GUIDANCE",
                PromptTemplateRegistry.VERSION_RESOURCE_GUIDANCE, providerId, aiProvider.getModel());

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
        AiStructuredResponse chainResp = executeWithChain(
                prompt, PromptTemplateRegistry.VERSION_RESOURCE_GUIDANCE,
                allowedUrls, userId, null, "RESOURCE_GUIDANCE");
        if (chainResp != null) {
            cacheService.put(cacheKey, chainResp);
            return chainResp;
        }

        AiStructuredResponse fallback = fallbackService.getResourceStructuredFallback(ctx);
        fallback.setSource("DETERMINISTIC_FALLBACK");
        fallback.setProviderStatus("FALLBACK");
        fallback.setModel(null);
        cacheService.put(cacheKey, fallback);
        saveLog(userId, null, prompt.getUserPrompt(), "Fallback response generated",
                "FALLBACK", "DETERMINISTIC_FALLBACK", PromptTemplateRegistry.VERSION_RESOURCE_GUIDANCE,
                "deterministic-rules-v1", "RESOURCE_GUIDANCE", 0L,
                "All eligible AI providers failed or rejected", null);
        return fallback;
    }

    // ==========================================
    // 6. GENERAL CAREER ASSISTANT ("Ask SkillPilot")
    // ==========================================
    public AiStructuredResponse askAssistant(String userId, String question, List<CareerAssistantContext.ChatMessage> history) {
        String providerId = activeProviderId();
        CareerAssistantContext ctx = contextBuilder.buildCareerAssistantContext(userId, question, history);
        AiPrompt prompt = promptRegistry.buildCareerAssistantPrompt(ctx);
        AiStructuredResponse chainResp = executeWithChain(
                prompt, PromptTemplateRegistry.VERSION_CAREER_ASSISTANT,
                Set.of(), userId, null, "CAREER_ASSISTANT");
        if (chainResp != null) {
            return chainResp;
        }

        AiStructuredResponse fallback = fallbackService.getAssistantStructuredFallback(ctx);
        fallback.setSource("DETERMINISTIC_FALLBACK");
        fallback.setProviderStatus("FALLBACK");
        fallback.setModel(null);
        saveLog(userId, null, prompt.getUserPrompt(), "Fallback response generated",
                "FALLBACK", "DETERMINISTIC_FALLBACK", PromptTemplateRegistry.VERSION_CAREER_ASSISTANT,
                "deterministic-rules-v1", "CAREER_ASSISTANT", 0L,
                "All eligible AI providers failed or rejected", null);
        return fallback;
    }

    // ==========================================
    // 7. ADMIN AI CONTROL & TELEMETRY
    // ==========================================
    public AiTelemetryStatusResponse getAdminAiStatus() {
        boolean globalOn = isGlobalAiEnabled();
        List<AiProvider> eligible = providerChain != null
                ? providerChain.getOrderedEligibleProviders()
                : (aiProvider.isEnabled() ? List.of(aiProvider) : List.of());
        boolean fallbackActive = !globalOn || eligible.isEmpty();
        String firstEligible = fallbackActive ? "DETERMINISTIC_FALLBACK" : eligible.get(0).getProviderId();

        String statusStr = !globalOn
                ? "GLOBALLY_DISABLED"
                : (eligible.isEmpty() ? "NO_PROVIDER_AVAILABLE" : "READY");

        long totalRequests = logRepository.count();
        long successful = logRepository.countByStatus("SUCCESS");
        long fallbackCount = logRepository.countByStatus("FALLBACK");
        Double avgLatency = logRepository.findAverageLatencyMs();

        Optional<AIGenerationLog> lastSuccessLog = logRepository.findFirstByStatusOrderByCreatedAtDesc("SUCCESS");
        LocalDateTime lastSuccess = lastSuccessLog.map(AIGenerationLog::getCreatedAt).orElse(null);
        String lastSuccessProvider = lastSuccessLog.map(AIGenerationLog::getSource).orElse(null);
        String lastSuccessModel = lastSuccessLog.map(AIGenerationLog::getModel).orElse(null);

        Optional<AIGenerationLog> lastLog = logRepository.findFirstByOrderByCreatedAtDesc();
        LocalDateTime lastReq = lastLog.map(AIGenerationLog::getCreatedAt).orElse(null);
        String lastActualSource = lastLog.map(AIGenerationLog::getSource).filter(s -> s != null && !s.isBlank()).orElse("NONE");
        String lastError = lastLog.map(AIGenerationLog::getErrorMessage).orElse(null);

        boolean keyPresent = false;
        if (!eligible.isEmpty()) {
            AiProvider primary = eligible.get(0);
            keyPresent = (primary instanceof OpenAiCompatibleAiProvider c && c.isKeyConfigured())
                    || (primary instanceof GeminiAiProvider g && g.isKeyConfigured())
                    || (geminiProperties != null && geminiProperties.getApiKey() != null && !geminiProperties.getApiKey().isBlank());
        } else if (aiProvider instanceof GeminiAiProvider g) {
            keyPresent = g.isKeyConfigured();
        } else if (geminiProperties != null && geminiProperties.getApiKey() != null && !geminiProperties.getApiKey().isBlank()) {
            keyPresent = true;
        }

        String displayProvider = fallbackActive ? "DETERMINISTIC_FALLBACK" : firstEligible;
        String displayModel = !fallbackActive && !eligible.isEmpty() ? eligible.get(0).getModel() : "";
        String currentSource = !globalOn
                ? "DETERMINISTIC_FALLBACK"
                : (!"NONE".equals(lastActualSource) ? lastActualSource : (fallbackActive ? "DETERMINISTIC_FALLBACK" : "NONE"));

        return AiTelemetryStatusResponse.builder()
                .status(statusStr)
                .connectionStatus(lastSuccessProvider != null ? "VERIFIED_BY_REQUEST" : "NOT_YET_TESTED")
                .fallbackStatus("AVAILABLE")
                .currentResponseSource(currentSource)
                .provider(displayProvider)
                .configuredModel(displayModel)
                .enabled(globalOn)
                .globalAiEnabled(globalOn)
                .fallbackActive(fallbackActive)
                .firstEligibleProvider(firstEligible)
                .lastActualResponseSource(lastActualSource)
                .lastSuccessfulProvider(lastSuccessProvider)
                .lastSuccessfulModel(lastSuccessModel)
                .apiKeyPresent(keyPresent)
                .apiKeyStatus(keyPresent ? "CONFIGURED" : "NOT_CONFIGURED")
                .timeoutMs(geminiProperties != null ? geminiProperties.getTimeoutMs() : 15000)
                .temperature(geminiProperties != null ? geminiProperties.getTemperature() : 0.1)
                .maxOutputTokens(geminiProperties != null ? geminiProperties.getMaxOutputTokens() : 1500)
                .cacheTtlMinutes(geminiProperties != null ? geminiProperties.getCacheTtlMinutes() : 60)
                .supportedPromptVersions(promptRegistry.getSupportedVersions())
                .totalRequests(totalRequests)
                .successfulRequests(successful)
                .failureRequests(fallbackCount)
                .averageLatencyMs(avgLatency != null ? Math.round(avgLatency * 10.0) / 10.0 : 0.0)
                .lastSuccessfulRequest(lastSuccess)
                .lastErrorMessage(lastError)
                .lastRequestTime(lastReq)
                .lastProviderTest(null)
                .lastProviderError(lastError)
                .providers(providerChain != null ? providerChain.getProviderStatusSummaries() : List.of())
                .build();
    }

    public AiHealthReport testAdminAiConnection() {
        if (!isGlobalAiEnabled()) {
            return AiHealthReport.builder()
                    .provider("GLOBAL")
                    .model("")
                    .status("GLOBALLY_DISABLED")
                    .enabled(false)
                    .connectionStatus("NOT CONNECTED")
                    .fallbackStatus("AVAILABLE")
                    .currentResponseSource("DETERMINISTIC_FALLBACK")
                    .message("Global AI master switch is OFF. Enable AI before running provider connection tests.")
                    .latencyMs(0)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
        return aiProvider.checkHealth();
    }

    public void setAiEnabled(boolean enabled) {
        if (runtimeConfigurationService != null) {
            runtimeConfigurationService.setGlobalAiEnabled(enabled);
        } else {
            aiProvider.setEnabled(enabled);
        }
        log.info("Admin updated GLOBAL AI master switch to: {}", enabled);
    }

    public void setAiModel(String model) {
        if (runtimeConfigurationService != null && providerChain != null && providerChain.getProvider("gemini") != null) {
            com.skillpilot.dto.request.AdminAiProviderConfigRequest req = new com.skillpilot.dto.request.AdminAiProviderConfigRequest();
            req.setModel(model);
            runtimeConfigurationService.configureProvider("gemini", req);
        } else {
            aiProvider.setModel(model);
        }
        log.info("Admin updated Gemini configured model via registry to: {}", model);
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
