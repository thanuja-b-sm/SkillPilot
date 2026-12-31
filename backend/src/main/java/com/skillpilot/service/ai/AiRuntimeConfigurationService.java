package com.skillpilot.service.ai;

import com.skillpilot.dto.ai.AdminAiProviderSummary;
import com.skillpilot.dto.ai.AdminAiProviderTestResult;
import com.skillpilot.dto.ai.AdminAiProvidersOverviewResponse;
import com.skillpilot.dto.request.AdminAiProviderConfigRequest;
import com.skillpilot.entity.AIGenerationLog;
import com.skillpilot.repository.AIGenerationLogRepository;
import com.skillpilot.service.ai.provider.AiHealthReport;
import com.skillpilot.service.ai.provider.AiProvider;
import com.skillpilot.service.ai.provider.AiProviderChain;
import com.skillpilot.service.ai.provider.GeminiAiProvider;
import com.skillpilot.service.ai.provider.OpenAiCompatibleAiProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe runtime management service for SkillPilot AI providers, the global AI master switch,
 * and optional inactivity-based global auto-shutdown.
 *
 * Security & persistence policy:
 * - Storage mode is strictly {@code RUNTIME_ONLY} (in-memory only).
 * - API keys are never persisted to the database, returned to the frontend,
 *   or written to logs/error messages.
 * - Runtime changes reset to environment defaults on application restart.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AiRuntimeConfigurationService {

    public static final String CONFIGURATION_MODE = "RUNTIME_ONLY";
    public static final String PERSISTENCE_NOTICE =
            "Runtime changes take effect immediately in memory only and reset to environment defaults when the backend restarts. API keys are never stored in the database.";
    private static final int MIN_IDLE_MINUTES = 1;
    private static final int MAX_IDLE_MINUTES = 24 * 60;

    private final AiProviderChain providerChain;
    private final AIGenerationLogRepository logRepository;
    private final AtomicBoolean globalAiEnabled = new AtomicBoolean(true);
    private final AtomicReference<String> globalDisabledReason = new AtomicReference<>(null);
    private final AtomicBoolean idleShutdownEnabled = new AtomicBoolean(false);
    private final AtomicLong idleShutdownMinutes = new AtomicLong(60L);
    private final AtomicInteger inFlightRequests = new AtomicInteger(0);
    private final AtomicLong timerGeneration = new AtomicLong(0L);
    private final AtomicReference<LocalDateTime> lastActivityAt = new AtomicReference<>(null);
    private final Object timerLock = new Object();
    private final ScheduledExecutorService idleScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "ai-idle-shutdown");
        t.setDaemon(true);
        return t;
    });
    private ScheduledFuture<?> pendingShutdown;
    private final Map<String, AdminAiProviderTestResult> lastTestResults = new ConcurrentHashMap<>();

    @PreDestroy
    public void shutdownScheduler() {
        synchronized (timerLock) {
            cancelPendingTimerLocked();
        }
        idleScheduler.shutdownNow();
    }

    public boolean isGlobalAiEnabled() {
        return globalAiEnabled.get();
    }

    public AdminAiProvidersOverviewResponse setGlobalAiEnabled(boolean enabled) {
        synchronized (timerLock) {
            globalAiEnabled.set(enabled);
            if (enabled) {
                globalDisabledReason.set(null);
                rescheduleIfIdleLocked();
            } else {
                globalDisabledReason.set("Disabled manually by administrator.");
                cancelPendingTimerLocked();
            }
        }
        log.info("Admin updated GLOBAL AI master switch to enabled={}", enabled);
        return getProvidersOverview();
    }

    /** Configures inactivity-based global AI auto-shutdown using hours and minutes. */
    public AdminAiProvidersOverviewResponse configureIdleShutdown(boolean enabled, int hours, int minutes) {
        if (hours < 0 || hours > 24 || minutes < 0 || minutes > 59) {
            throw new IllegalArgumentException("Hours must be 0-24 and minutes must be 0-59");
        }
        long totalMinutes = (hours * 60L) + minutes;
        if (enabled && (totalMinutes < MIN_IDLE_MINUTES || totalMinutes > MAX_IDLE_MINUTES)) {
            throw new IllegalArgumentException("Idle auto-shutdown duration must be between 1 minute and 24 hours");
        }
        synchronized (timerLock) {
            idleShutdownEnabled.set(enabled);
            if (totalMinutes > 0) {
                idleShutdownMinutes.set(totalMinutes);
            }
            if (enabled && globalAiEnabled.get() && inFlightRequests.get() == 0) {
                rescheduleIfIdleLocked();
            } else {
                cancelPendingTimerLocked();
            }
        }
        log.info("Admin updated AI idle auto-shutdown: enabled={}, duration={}m", enabled, totalMinutes);
        return getProvidersOverview();
    }

    /** Marks the start of an active LLM request so idle shutdown cannot interrupt execution. */
    public void onRequestStart() {
        synchronized (timerLock) {
            inFlightRequests.incrementAndGet();
            lastActivityAt.set(LocalDateTime.now());
            cancelPendingTimerLocked();
        }
    }

    /** Marks completion of an active LLM request and restarts the idle timer when completely idle. */
    public void onRequestEnd() {
        synchronized (timerLock) {
            int remaining = Math.max(0, inFlightRequests.decrementAndGet());
            lastActivityAt.set(LocalDateTime.now());
            if (remaining == 0 && globalAiEnabled.get() && idleShutdownEnabled.get()) {
                rescheduleIfIdleLocked();
            }
        }
    }

    private void rescheduleIfIdleLocked() {
        cancelPendingTimerLocked();
        if (!idleShutdownEnabled.get() || !globalAiEnabled.get() || inFlightRequests.get() > 0) {
            return;
        }
        long gen = timerGeneration.incrementAndGet();
        long delayMs = TimeUnit.MINUTES.toMillis(idleShutdownMinutes.get());
        pendingShutdown = idleScheduler.schedule(() -> handleIdleTimerFired(gen), delayMs, TimeUnit.MILLISECONDS);
    }

    private void cancelPendingTimerLocked() {
        timerGeneration.incrementAndGet();
        if (pendingShutdown != null) {
            pendingShutdown.cancel(false);
            pendingShutdown = null;
        }
    }

    /** Package-private for deterministic unit testing of timer expiration & generation checks. */
    void scheduleIdleShutdownDelayMsForTest(long delayMs) {
        synchronized (timerLock) {
            cancelPendingTimerLocked();
            if (!idleShutdownEnabled.get() || !globalAiEnabled.get() || inFlightRequests.get() > 0) {
                return;
            }
            long gen = timerGeneration.incrementAndGet();
            pendingShutdown = idleScheduler.schedule(() -> handleIdleTimerFired(gen), delayMs, TimeUnit.MILLISECONDS);
        }
    }

    /** Package-private current timer generation for stale-timer unit tests. */
    long currentTimerGenerationForTest() {
        return timerGeneration.get();
    }

    void handleIdleTimerFired(long firedGeneration) {
        synchronized (timerLock) {
            if (firedGeneration != timerGeneration.get()) {
                return; // Stale timer cancelled by newer activity
            }
            if (!idleShutdownEnabled.get() || !globalAiEnabled.get() || inFlightRequests.get() > 0) {
                return;
            }
            long mins = idleShutdownMinutes.get();
            globalAiEnabled.set(false);
            globalDisabledReason.set("Automatically disabled after " + formatDuration(mins) + " of inactivity.");
            pendingShutdown = null;
            log.info("GLOBAL AI master switch automatically disabled after {} of inactivity", formatDuration(mins));
        }
    }

    private String formatDuration(long totalMinutes) {
        long h = totalMinutes / 60;
        long m = totalMinutes % 60;
        if (h > 0 && m > 0) return h + (h == 1 ? " hour " : " hours ") + "and " + m + (m == 1 ? " minute" : " minutes");
        if (h > 0) return h + (h == 1 ? " hour" : " hours");
        return m + (m == 1 ? " minute" : " minutes");
    }

    public AdminAiProvidersOverviewResponse getProvidersOverview() {
        boolean globalOn = globalAiEnabled.get();
        long totalMins = idleShutdownMinutes.get();
        int hours = (int) (totalMins / 60);
        int mins = (int) (totalMins % 60);
        List<String> order = providerChain.getProviderOrder();
        List<AiProvider> eligible = providerChain.getOrderedEligibleProviders();
        String firstEligible = !globalOn
                ? "DETERMINISTIC_FALLBACK"
                : (eligible.isEmpty() ? "DETERMINISTIC_FALLBACK" : eligible.get(0).getProviderId());
        boolean fallbackActive = !globalOn || eligible.isEmpty();

        String globalStatus = !globalOn
                ? "GLOBALLY_DISABLED"
                : (eligible.isEmpty() ? "NO_PROVIDER_AVAILABLE" : "READY");

        String lastSource = "NONE";
        String lastSuccessProvider = null;
        String lastSuccessModel = null;
        try {
            lastSource = logRepository.findFirstByOrderByCreatedAtDesc()
                    .map(AIGenerationLog::getSource)
                    .filter(s -> s != null && !s.isBlank())
                    .orElse("NONE");
            Optional<AIGenerationLog> lastSuccess = logRepository.findFirstByStatusOrderByCreatedAtDesc("SUCCESS");
            if (lastSuccess.isPresent()) {
                lastSuccessProvider = lastSuccess.get().getSource();
                lastSuccessModel = lastSuccess.get().getModel();
            }
        } catch (Exception ignored) {
            // Read-only telemetry lookup must not break provider management
        }

        List<AdminAiProviderSummary> summaries = new ArrayList<>();
        for (int i = 0; i < order.size(); i++) {
            String id = order.get(i);
            AiProvider provider = providerChain.getProvider(id);
            if (provider == null) continue;
            summaries.add(toSummary(provider, i));
        }

        return AdminAiProvidersOverviewResponse.builder()
                .globalAiEnabled(globalOn)
                .globalStatus(globalStatus)
                .globalDisabledReason(globalDisabledReason.get())
                .idleShutdownEnabled(idleShutdownEnabled.get())
                .idleShutdownHours(hours)
                .idleShutdownMinutes(mins)
                .idleShutdownTimeoutMinutes(totalMins)
                .activeRequestCount(inFlightRequests.get())
                .lastActivityAt(lastActivityAt.get())
                .configurationMode(CONFIGURATION_MODE)
                .persistenceNotice(PERSISTENCE_NOTICE)
                .providerOrder(order)
                .firstEligibleProvider(firstEligible)
                .lastActualResponseSource(lastSource)
                .lastSuccessfulProvider(lastSuccessProvider)
                .lastSuccessfulModel(lastSuccessModel)
                .fallbackActive(fallbackActive)
                .providers(summaries)
                .build();
    }

    public AdminAiProvidersOverviewResponse configureProvider(String rawProviderId, AdminAiProviderConfigRequest request) {
        AiProvider provider = requireProvider(rawProviderId);
        String normalizedId = provider.getProviderName().toLowerCase(Locale.ROOT);

        if (provider instanceof OpenAiCompatibleAiProvider compat) {
            boolean clearKey = Boolean.TRUE.equals(request.getClearApiKey());
            compat.updateRuntimeSettings(
                    request.getEnabled(),
                    request.getModel(),
                    request.getBaseUrl(),
                    request.getApiKey(),
                    clearKey,
                    request.getConnectTimeoutMs(),
                    request.getTimeoutMs(),
                    request.getMaxOutputTokens(),
                    request.getContextWindowTokens()
            );
            lastTestResults.remove(normalizedId);
            log.info("Admin updated runtime configuration for provider {} (enabled={}, model={}, keyUpdated={}, keyCleared={})",
                    provider.getProviderId(),
                    compat.isEnabled(),
                    compat.getModel(),
                    request.getApiKey() != null && !request.getApiKey().isBlank(),
                    clearKey);
        } else if (provider instanceof GeminiAiProvider gemini) {
            if (request.getBaseUrl() != null && !request.getBaseUrl().isBlank()) {
                throw new IllegalArgumentException("Base URL cannot be changed for Gemini provider.");
            }
            if (Boolean.TRUE.equals(request.getClearApiKey())) {
                throw new IllegalArgumentException("Gemini API key is managed by environment variables and cannot be cleared at runtime.");
            }
            if (request.getApiKey() != null && !request.getApiKey().isBlank()) {
                throw new IllegalArgumentException("Gemini API key is managed by environment variables (GEMINI_API_KEY) and is not overwritten at runtime.");
            }
            boolean nextEnabled = request.getEnabled() != null ? request.getEnabled() : gemini.isEnabled();
            String nextModel = request.getModel() != null ? request.getModel().trim() : gemini.getModel();
            if (nextEnabled && (nextModel == null || nextModel.isBlank())) {
                throw new IllegalArgumentException("Model name must be configured before enabling GEMINI");
            }
            if (nextEnabled && !gemini.isKeyConfigured()) {
                throw new IllegalArgumentException("GEMINI_API_KEY is not configured in environment variables.");
            }
            gemini.setModel(nextModel);
            gemini.setEnabled(nextEnabled);
            lastTestResults.remove(normalizedId);
            log.info("Admin updated runtime configuration for provider GEMINI (enabled={}, model={})",
                    gemini.isEnabled(), gemini.getModel());
        } else {
            throw new IllegalArgumentException("Provider " + rawProviderId + " does not support runtime configuration.");
        }

        return getProvidersOverview();
    }

    public AdminAiProvidersOverviewResponse toggleProvider(String rawProviderId, boolean enabled) {
        AiProvider provider = requireProvider(rawProviderId);
        String normalizedId = provider.getProviderName().toLowerCase(Locale.ROOT);

        if (provider instanceof OpenAiCompatibleAiProvider compat) {
            compat.updateRuntimeSettings(enabled, null, null, null, false, null, null);
        } else if (provider instanceof GeminiAiProvider gemini) {
            if (enabled && !gemini.isKeyConfigured()) {
                throw new IllegalArgumentException("GEMINI_API_KEY is not configured in environment variables.");
            }
            if (enabled && (gemini.getModel() == null || gemini.getModel().isBlank())) {
                throw new IllegalArgumentException("Model name must be configured before enabling GEMINI");
            }
            gemini.setEnabled(enabled);
        } else {
            provider.setEnabled(enabled);
        }

        lastTestResults.remove(normalizedId);
        log.info("Admin toggled AI provider {} enabled={}", provider.getProviderId(), enabled);
        return getProvidersOverview();
    }

    public AdminAiProvidersOverviewResponse updateProviderOrder(List<String> newOrder) {
        List<String> updated = providerChain.updateOrder(newOrder);
        log.info("Admin updated AI provider failover order to {}", updated);
        return getProvidersOverview();
    }

    /**
     * Explicit administrator connection probe.
     * Never writes to student AIGenerationLog and never disables any provider on failure.
     */
    public AdminAiProviderTestResult testProviderConnection(String rawProviderId) {
        AiProvider provider = requireProvider(rawProviderId);
        String normalizedId = provider.getProviderName().toLowerCase(Locale.ROOT);
        AdminAiProviderTestResult result;

        if (provider instanceof OpenAiCompatibleAiProvider compat) {
            result = compat.testConnection();
        } else if (provider instanceof GeminiAiProvider gemini) {
            AiHealthReport report = gemini.checkHealth();
            result = AdminAiProviderTestResult.builder()
                    .providerId(gemini.getProviderId())
                    .status(mapGeminiStatus(report.getStatus()))
                    .message(report.getMessage() != null ? report.getMessage() : "No message returned")
                    .model(gemini.getModel())
                    .latencyMs(Math.max(0L, report.getLatencyMs()))
                    .testedAt(LocalDateTime.now())
                    .build();
        } else {
            AiHealthReport report = provider.checkHealth();
            result = AdminAiProviderTestResult.builder()
                    .providerId(provider.getProviderId())
                    .status(report.getStatus() != null ? report.getStatus() : "UNKNOWN_ERROR")
                    .message(report.getMessage() != null ? report.getMessage() : "No message returned")
                    .model(provider.getModel())
                    .latencyMs(Math.max(0L, report.getLatencyMs()))
                    .testedAt(LocalDateTime.now())
                    .build();
        }

        lastTestResults.put(normalizedId, result);
        log.info("Admin tested AI provider {} -> status={} latencyMs={}",
                provider.getProviderId(), result.getStatus(), result.getLatencyMs());
        return result;
    }

    private AiProvider requireProvider(String rawProviderId) {
        if (rawProviderId == null || rawProviderId.isBlank()) {
            throw new IllegalArgumentException("Provider ID is required");
        }
        AiProvider provider = providerChain.getProvider(rawProviderId);
        if (provider == null) {
            throw new IllegalArgumentException("Unknown AI provider: " + rawProviderId);
        }
        return provider;
    }

    private AdminAiProviderSummary toSummary(AiProvider provider, int orderIndex) {
        String normalizedId = provider.getProviderName().toLowerCase(Locale.ROOT);
        AdminAiProviderTestResult lastTest = lastTestResults.get(normalizedId);

        if (provider instanceof OpenAiCompatibleAiProvider compat) {
            return AdminAiProviderSummary.builder()
                    .providerId(compat.getProviderId())
                    .displayName(compat.getDisplayName())
                    .type(compat.isLocal() ? "LOCAL" : "CLOUD")
                    .enabled(compat.isEnabled())
                    .model(compat.getModel())
                    .baseUrl(compat.getBaseUrl())
                    .apiKeyConfigured(compat.isKeyConfigured())
                    .requireApiKey(compat.isRequireApiKey())
                    .eligible(compat.isEligible())
                    .orderIndex(orderIndex)
                    .configurationMode(CONFIGURATION_MODE)
                    .keySource(compat.getKeySource())
                    .connectTimeoutMs(compat.getConnectTimeoutMs())
                    .timeoutMs(compat.getTimeoutMs())
                    .maxOutputTokens(compat.getMaxOutputTokens())
                    .contextWindowTokens(compat.getContextWindowTokens())
                    .lastTestStatus(lastTest != null ? lastTest.getStatus() : null)
                    .lastTestMessage(lastTest != null ? lastTest.getMessage() : null)
                    .lastTestLatencyMs(lastTest != null ? lastTest.getLatencyMs() : null)
                    .lastTestAt(lastTest != null ? lastTest.getTestedAt() : null)
                    .build();
        }

        boolean isGemini = provider instanceof GeminiAiProvider;
        boolean keyConfigured = isGemini && ((GeminiAiProvider) provider).isKeyConfigured();
        boolean eligible = provider.isEnabled() && (!isGemini || keyConfigured)
                && provider.getModel() != null && !provider.getModel().isBlank();

        return AdminAiProviderSummary.builder()
                .providerId(provider.getProviderId())
                .displayName(isGemini ? "Google Gemini" : provider.getProviderId())
                .type("CLOUD")
                .enabled(provider.isEnabled())
                .model(provider.getModel())
                .baseUrl(null)
                .apiKeyConfigured(keyConfigured)
                .requireApiKey(true)
                .eligible(eligible)
                .orderIndex(orderIndex)
                .configurationMode(CONFIGURATION_MODE)
                .keySource(keyConfigured ? "ENVIRONMENT" : "NOT_CONFIGURED")
                .connectTimeoutMs(null)
                .timeoutMs(null)
                .lastTestStatus(lastTest != null ? lastTest.getStatus() : null)
                .lastTestMessage(lastTest != null ? lastTest.getMessage() : null)
                .lastTestLatencyMs(lastTest != null ? lastTest.getLatencyMs() : null)
                .lastTestAt(lastTest != null ? lastTest.getTestedAt() : null)
                .build();
    }

    private String mapGeminiStatus(String status) {
        if (status == null) return "UNKNOWN_ERROR";
        return switch (status) {
            case "GEMINI_CONNECTED", "CONNECTED" -> "CONNECTED";
            case "GEMINI_AUTH_ERROR", "GEMINI_PROJECT_DENIED" -> "INVALID_CREDENTIALS";
            case "GEMINI_MODEL_ERROR" -> "MODEL_UNAVAILABLE";
            case "GEMINI_QUOTA_ERROR" -> "RATE_LIMITED";
            case "FALLBACK_ONLY", "DISABLED" -> "INVALID_CONFIGURATION";
            case "GEMINI_UNAVAILABLE" -> "PROVIDER_UNAVAILABLE";
            default -> "UNKNOWN_ERROR";
        };
    }
}
