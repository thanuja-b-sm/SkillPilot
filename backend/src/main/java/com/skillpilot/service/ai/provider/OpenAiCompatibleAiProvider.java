package com.skillpilot.service.ai.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.config.AiMultiProviderProperties.ProviderSettings;
import com.skillpilot.service.LearningResourceHttpVerifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Compact OpenAI Chat Completions-compatible {@link AiProvider} built on Java 17 HttpClient.
 * Supports OpenRouter, other compatible cloud APIs, and local Ollama through configuration only.
 *
 * Security invariants:
 * - Never logs API keys or includes them in exception messages / health reports.
 * - Uses Authorization: Bearer header only (never query strings).
 * - Blocks localhost and private/non-public IPs for cloud providers.
 * - Permits explicitly configured localhost/loopback only when {@code local = true}.
 */
public class OpenAiCompatibleAiProvider implements AiProvider {

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleAiProvider.class);
    private static final int MAX_TRANSIENT_RETRIES = 1;
    private static final long RETRY_BACKOFF_MS = 200L;

    private static final int MAX_TEST_TIMEOUT_MS = 8000;
    private static final int MAX_LOCAL_TEST_TIMEOUT_MS = 25000;
    private static final int MAX_TEST_TOKENS = 256;

    private final ProviderSettings settings;
    private final ObjectMapper objectMapper;
    private final Object configLock = new Object();
    private volatile HttpClient httpClient;
    private volatile boolean runtimeKeyOverridden = false;

    public OpenAiCompatibleAiProvider(ProviderSettings settings, ObjectMapper objectMapper) {
        this.settings = settings;
        this.objectMapper = objectMapper;
        int connectTimeout = settings.getConnectTimeoutMs() > 0 ? settings.getConnectTimeoutMs() : 5000;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeout))
                .build();
    }

    private record RuntimeSnapshot(
            boolean enabled,
            String baseUrl,
            String apiKey,
            String model,
            boolean local,
            boolean requireApiKey,
            boolean responseFormatJson,
            int connectTimeoutMs,
            int timeoutMs,
            double temperature,
            int maxOutputTokens,
            Integer contextWindowTokens,
            String httpReferer,
            String xTitle,
            boolean runtimeKeyOverridden
    ) {}

    private RuntimeSnapshot snapshot() {
        synchronized (configLock) {
            return new RuntimeSnapshot(
                    settings.isEnabled(),
                    settings.getBaseUrl(),
                    settings.getApiKey() != null ? settings.getApiKey() : "",
                    settings.getModel() != null ? settings.getModel() : "",
                    settings.isLocal(),
                    settings.isRequireApiKey(),
                    settings.isResponseFormatJson(),
                    settings.getConnectTimeoutMs() > 0 ? settings.getConnectTimeoutMs() : 5000,
                    settings.getTimeoutMs() > 0 ? settings.getTimeoutMs() : (settings.isLocal() ? 120000 : 30000),
                    settings.getTemperature(),
                    settings.getMaxOutputTokens() > 0 ? settings.getMaxOutputTokens() : (settings.isLocal() ? 2048 : 1500),
                    settings.getContextWindowTokens(),
                    settings.getHttpReferer(),
                    settings.getXTitle(),
                    runtimeKeyOverridden
            );
        }
    }

    public int getMaxOutputTokens() {
        synchronized (configLock) {
            return settings.getMaxOutputTokens() > 0 ? settings.getMaxOutputTokens() : (settings.isLocal() ? 2048 : 1500);
        }
    }

    public Integer getContextWindowTokens() {
        synchronized (configLock) {
            return settings.getContextWindowTokens();
        }
    }

    public String getBaseUrl() {
        synchronized (configLock) {
            return settings.getBaseUrl() != null ? settings.getBaseUrl() : "";
        }
    }

    public int getConnectTimeoutMs() {
        synchronized (configLock) {
            return settings.getConnectTimeoutMs() > 0 ? settings.getConnectTimeoutMs() : 5000;
        }
    }

    public int getTimeoutMs() {
        synchronized (configLock) {
            return settings.getTimeoutMs() > 0 ? settings.getTimeoutMs() : 15000;
        }
    }

    public String getKeySource() {
        synchronized (configLock) {
            if (!settings.isRequireApiKey() && (settings.getApiKey() == null || settings.getApiKey().isBlank())) {
                return "NOT_REQUIRED";
            }
            if (settings.getApiKey() == null || settings.getApiKey().isBlank()) {
                return "NOT_CONFIGURED";
            }
            return runtimeKeyOverridden ? "RUNTIME_ONLY" : "ENVIRONMENT";
        }
    }

    /**
     * Atomically updates mutable runtime configuration for this provider.
     * Validates URL safety and readiness invariants before applying any mutation.
     */
    public void updateRuntimeSettings(
            Boolean enabled,
            String model,
            String baseUrl,
            String apiKey,
            boolean clearApiKey,
            Integer connectTimeoutMs,
            Integer timeoutMs) {
        updateRuntimeSettings(enabled, model, baseUrl, apiKey, clearApiKey, connectTimeoutMs, timeoutMs, null, null);
    }

    public void updateRuntimeSettings(
            Boolean enabled,
            String model,
            String baseUrl,
            String apiKey,
            boolean clearApiKey,
            Integer connectTimeoutMs,
            Integer timeoutMs,
            Integer maxOutputTokens,
            Integer contextWindowTokens) {
        synchronized (configLock) {
            String nextBaseUrl = (baseUrl != null && !baseUrl.isBlank()) ? baseUrl.trim() : settings.getBaseUrl();
            String nextModel = (model != null) ? model.trim() : (settings.getModel() != null ? settings.getModel().trim() : "");
            boolean nextEnabled = (enabled != null) ? enabled : settings.isEnabled();
            int nextConnect = (connectTimeoutMs != null) ? connectTimeoutMs : (settings.getConnectTimeoutMs() > 0 ? settings.getConnectTimeoutMs() : 5000);
            int nextTimeout = (timeoutMs != null) ? timeoutMs : (settings.getTimeoutMs() > 0 ? settings.getTimeoutMs() : (settings.isLocal() ? 120000 : 30000));
            int nextMaxTokens = (maxOutputTokens != null) ? maxOutputTokens : (settings.getMaxOutputTokens() > 0 ? settings.getMaxOutputTokens() : (settings.isLocal() ? 2048 : 1500));
            Integer nextCtx = settings.isLocal()
                    ? (contextWindowTokens != null ? contextWindowTokens : settings.getContextWindowTokens())
                    : settings.getContextWindowTokens();

            String nextApiKey = settings.getApiKey() != null ? settings.getApiKey() : "";
            boolean nextOverridden = runtimeKeyOverridden;
            if (clearApiKey) {
                nextApiKey = "";
                nextOverridden = true;
            } else if (apiKey != null && !apiKey.isBlank()) {
                nextApiKey = apiKey.trim();
                nextOverridden = true;
            }

            if (nextBaseUrl != null && !nextBaseUrl.isBlank()) {
                Optional<String> urlErr = validateBaseUrl(nextBaseUrl, settings.isLocal());
                if (urlErr.isPresent()) {
                    throw new IllegalArgumentException(urlErr.get());
                }
            } else if (nextEnabled) {
                throw new IllegalArgumentException("Base URL must be configured before enabling " + getProviderId());
            }

            if (nextEnabled && nextModel.isBlank()) {
                throw new IllegalArgumentException("Model name must be configured before enabling " + getProviderId());
            }
            if (nextEnabled && settings.isRequireApiKey() && nextApiKey.isBlank()) {
                throw new IllegalArgumentException("API key is required before enabling " + getProviderId());
            }
            if (maxOutputTokens != null && (nextMaxTokens < 256 || nextMaxTokens > 3072)) {
                throw new IllegalArgumentException("Generation token budget must be between 256 and 3072");
            }
            if (settings.isLocal() && contextWindowTokens != null && (nextCtx < 1024 || nextCtx > 32768)) {
                throw new IllegalArgumentException("Context window must be between 1024 and 32768 tokens");
            }

            boolean rebuildClient = nextConnect != settings.getConnectTimeoutMs();
            settings.setEnabled(nextEnabled);
            settings.setModel(nextModel);
            settings.setBaseUrl(nextBaseUrl);
            settings.setApiKey(nextApiKey);
            settings.setConnectTimeoutMs(nextConnect);
            settings.setTimeoutMs(nextTimeout);
            settings.setMaxOutputTokens(nextMaxTokens);
            if (settings.isLocal()) {
                settings.setContextWindowTokens(nextCtx);
            }
            this.runtimeKeyOverridden = nextOverridden;

            if (rebuildClient) {
                this.httpClient = HttpClient.newBuilder()
                        .connectTimeout(Duration.ofMillis(nextConnect))
                        .build();
            }
        }
    }

    /**
     * Explicit admin connection probe using a minimal bounded chat-completion request.
     * Does not retry and never logs or returns raw API keys.
     */
    public com.skillpilot.dto.ai.AdminAiProviderTestResult testConnection() {
        long start = System.currentTimeMillis();
        RuntimeSnapshot cfg = snapshot();

        if (!cfg.enabled()) {
            return testResult("INVALID_CONFIGURATION", "Provider is disabled. Enable it before testing.", cfg.model(), 0L);
        }
        if (cfg.requireApiKey() && cfg.apiKey().isBlank()) {
            return testResult("INVALID_CONFIGURATION", "API key is not configured.", cfg.model(), 0L);
        }
        if (cfg.model().isBlank()) {
            return testResult("INVALID_CONFIGURATION", "Model name is not configured.", cfg.model(), 0L);
        }
        Optional<String> urlError = validateBaseUrl(cfg.baseUrl(), cfg.local());
        if (urlError.isPresent()) {
            return testResult("INVALID_CONFIGURATION", urlError.get(), cfg.model(), 0L);
        }

        String endpoint = cfg.local()
                ? resolveOllamaNativeChatEndpoint(cfg.baseUrl())
                : normalizeBaseUrl(cfg.baseUrl()) + "/chat/completions";
        int maxProbeTimeout = cfg.local() ? MAX_LOCAL_TEST_TIMEOUT_MS : MAX_TEST_TIMEOUT_MS;
        int probeTimeout = Math.max(1000, Math.min(cfg.timeoutMs(), maxProbeTimeout));

        String payload;
        try {
            if (cfg.local()) {
                payload = buildOllamaNativePayload(
                        AiPrompt.builder().userPrompt("Reply with OK.").contextType("HEALTH_CHECK").build(),
                        cfg, MAX_TEST_TOKENS, 0.0, false);
            } else {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("model", cfg.model());
                body.put("messages", List.of(Map.of("role", "user", "content", "Reply with OK.")));
                body.put("max_tokens", MAX_TEST_TOKENS);
                body.put("temperature", 0.0);
                payload = objectMapper.writeValueAsString(body);
            }
        } catch (Exception e) {
            return testResult("UNKNOWN_ERROR", "Failed to serialize probe request.", cfg.model(), 0L);
        }

        try {
            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofMillis(probeTimeout))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload));

            if (!cfg.apiKey().isBlank()) {
                reqBuilder.header("Authorization", "Bearer " + cfg.apiKey().trim());
            }
            if (cfg.httpReferer() != null && !cfg.httpReferer().isBlank()) {
                reqBuilder.header("HTTP-Referer", cfg.httpReferer().trim());
            }
            if (cfg.xTitle() != null && !cfg.xTitle().isBlank()) {
                reqBuilder.header("X-Title", cfg.xTitle().trim());
            }

            HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());
            long latency = Math.max(0L, System.currentTimeMillis() - start);
            int status = response.statusCode();

            if (status >= 200 && status < 300) {
                AiProviderResponse parsed = cfg.local()
                        ? parseOllamaNativeResponse(response.body(), "probe", latency, cfg)
                        : parseSuccessResponse(response.body(), "probe", latency, cfg);
                if (parsed.isSuccess()) {
                    return testResult("CONNECTED", "Connection verified and model responded.", parsed.getModel(), latency);
                }
                return testResult("UNKNOWN_ERROR", sanitizeError(parsed.getErrorMessage(), cfg.apiKey()), cfg.model(), latency);
            }

            String errSummary = sanitizeError(extractSafeError(response.body(), status), cfg.apiKey());
            String classified = classifyHttpStatus(status, errSummary);
            return testResult(classified, "HTTP " + status + ": " + errSummary, cfg.model(), latency);
        } catch (java.net.http.HttpTimeoutException e) {
            long latency = Math.max(0L, System.currentTimeMillis() - start);
            return testResult("TIMEOUT", "Connection test timed out after " + probeTimeout + " ms.", cfg.model(), latency);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            long latency = Math.max(0L, System.currentTimeMillis() - start);
            return testResult("UNKNOWN_ERROR", "Connection test interrupted.", cfg.model(), latency);
        } catch (Exception e) {
            long latency = Math.max(0L, System.currentTimeMillis() - start);
            String msg = sanitizeError(e.getClass().getSimpleName() + ": " + (e.getMessage() != null ? e.getMessage() : "connection error"), cfg.apiKey());
            return testResult("PROVIDER_UNAVAILABLE", msg, cfg.model(), latency);
        }
    }

    private com.skillpilot.dto.ai.AdminAiProviderTestResult testResult(String status, String message, String model, long latencyMs) {
        return com.skillpilot.dto.ai.AdminAiProviderTestResult.builder()
                .providerId(getProviderId())
                .status(status)
                .message(message)
                .model(model)
                .latencyMs(latencyMs)
                .testedAt(LocalDateTime.now())
                .build();
    }

    private String classifyHttpStatus(int status, String errorSummary) {
        String lower = errorSummary != null ? errorSummary.toLowerCase(Locale.ROOT) : "";
        if (status == 401 || status == 403 || lower.contains("invalid api key") || lower.contains("unauthorized")) {
            return "INVALID_CREDENTIALS";
        }
        if (status == 404 || lower.contains("model not found") || lower.contains("no such model") || lower.contains("does not exist")) {
            return "MODEL_UNAVAILABLE";
        }
        if (status == 429 || lower.contains("rate limit") || lower.contains("quota")) {
            return "RATE_LIMITED";
        }
        if (status >= 500) {
            return "PROVIDER_UNAVAILABLE";
        }
        if (status == 400 && lower.contains("model")) {
            return "MODEL_UNAVAILABLE";
        }
        return "UNKNOWN_ERROR";
    }

    @Override
    public String getProviderName() {
        return settings.getProviderId() != null && !settings.getProviderId().isBlank()
                ? settings.getProviderId().trim().toLowerCase(Locale.ROOT)
                : "openai-compatible";
    }

    @Override
    public String getProviderId() {
        return getProviderName().toUpperCase(Locale.ROOT);
    }

    public String getDisplayName() {
        return settings.getDisplayName() != null && !settings.getDisplayName().isBlank()
                ? settings.getDisplayName()
                : getProviderId();
    }

    public boolean isLocal() {
        return settings.isLocal();
    }

    public boolean isRequireApiKey() {
        return settings.isRequireApiKey();
    }

    public boolean isKeyConfigured() {
        synchronized (configLock) {
            return settings.getApiKey() != null && !settings.getApiKey().isBlank();
        }
    }

    public boolean isEligible() {
        RuntimeSnapshot cfg = snapshot();
        if (!cfg.enabled()) return false;
        if (cfg.requireApiKey() && cfg.apiKey().isBlank()) return false;
        if (cfg.model().isBlank()) return false;
        return validateBaseUrl(cfg.baseUrl(), cfg.local()).isEmpty();
    }

    @Override
    public String getModel() {
        synchronized (configLock) {
            return settings.getModel() != null ? settings.getModel() : "";
        }
    }

    @Override
    public boolean isEnabled() {
        synchronized (configLock) {
            return settings.isEnabled();
        }
    }

    @Override
    public void setEnabled(boolean enabled) {
        synchronized (configLock) {
            settings.setEnabled(enabled);
        }
    }

    @Override
    public void setModel(String model) {
        if (model != null && !model.isBlank()) {
            synchronized (configLock) {
                settings.setModel(model.trim());
            }
        }
    }

    @Override
    public AiProviderResponse generate(AiPrompt prompt) {
        String correlationId = UUID.randomUUID().toString();
        long start = System.currentTimeMillis();
        RuntimeSnapshot cfg = snapshot();

        if (!cfg.enabled()) {
            return failure(correlationId, start, "Provider is disabled", cfg);
        }
        if (cfg.requireApiKey() && cfg.apiKey().isBlank()) {
            return failure(correlationId, start, "API key is not configured", cfg);
        }
        if (cfg.model().isBlank()) {
            return failure(correlationId, start, "Model name is not configured", cfg);
        }

        Optional<String> urlError = validateBaseUrl(cfg.baseUrl(), cfg.local());
        if (urlError.isPresent()) {
            return failure(correlationId, start, urlError.get(), cfg);
        }

        String endpoint = cfg.local()
                ? resolveOllamaNativeChatEndpoint(cfg.baseUrl())
                : normalizeBaseUrl(cfg.baseUrl()) + "/chat/completions";
        int timeoutMs = cfg.timeoutMs();

        String payload;
        try {
            payload = cfg.local()
                    ? buildOllamaNativePayload(prompt, cfg, cfg.maxOutputTokens(), cfg.temperature(), true)
                    : buildRequestPayload(prompt, cfg);
        } catch (Exception e) {
            return failure(correlationId, start, "Failed to serialize request payload", cfg);
        }

        for (int attempt = 0; attempt <= MAX_TRANSIENT_RETRIES; attempt++) {
            try {
                HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                        .uri(URI.create(endpoint))
                        .timeout(Duration.ofMillis(timeoutMs))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(payload));

                if (!cfg.apiKey().isBlank()) {
                    reqBuilder.header("Authorization", "Bearer " + cfg.apiKey().trim());
                }
                if (cfg.httpReferer() != null && !cfg.httpReferer().isBlank()) {
                    reqBuilder.header("HTTP-Referer", cfg.httpReferer().trim());
                }
                if (cfg.xTitle() != null && !cfg.xTitle().isBlank()) {
                    reqBuilder.header("X-Title", cfg.xTitle().trim());
                }

                HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());
                long latency = System.currentTimeMillis() - start;
                int status = response.statusCode();

                if (status >= 200 && status < 300) {
                    return cfg.local()
                            ? parseOllamaNativeResponse(response.body(), correlationId, latency, cfg)
                            : parseSuccessResponse(response.body(), correlationId, latency, cfg);
                }

                String errorSummary = sanitizeError(extractSafeError(response.body(), status), cfg.apiKey());
                log.warn("Provider {} returned HTTP {} [correlationId={}]: {}", getProviderId(), status, correlationId, errorSummary);

                // Bounded single retry only on transient 429 or 5xx
                if ((status == 429 || status >= 500) && attempt < MAX_TRANSIENT_RETRIES) {
                    sleepQuietly(RETRY_BACKOFF_MS);
                    continue;
                }

                return failure(correlationId, start, "HTTP " + status + ": " + errorSummary, cfg);
            } catch (java.net.http.HttpTimeoutException e) {
                log.warn("Provider {} timed out [correlationId={}]", getProviderId(), correlationId);
                return failure(correlationId, start, "Provider request timed out", cfg);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return failure(correlationId, start, "Provider request interrupted", cfg);
            } catch (Exception e) {
                String safeMsg = sanitizeError(e.getClass().getSimpleName() + ": " + (e.getMessage() != null ? e.getMessage() : "connection error"), cfg.apiKey());
                log.warn("Provider {} request error [correlationId={}]: {}", getProviderId(), correlationId, safeMsg);
                return failure(correlationId, start, safeMsg, cfg);
            }
        }
        return failure(correlationId, start, "Provider request exhausted retries", cfg);
    }

    @Override
    public AiHealthReport checkHealth() {
        long start = System.currentTimeMillis();
        RuntimeSnapshot cfg = snapshot();
        boolean keyPresent = !cfg.apiKey().isBlank();
        if (!cfg.enabled()) {
            return AiHealthReport.builder()
                    .provider(getProviderName()).model(cfg.model()).status("DISABLED")
                    .enabled(false).connectionStatus("NOT CONNECTED").fallbackStatus("AVAILABLE")
                    .currentResponseSource("FALLBACK").apiKeyPresent(keyPresent)
                    .message("Provider is disabled by configuration.").latencyMs(0)
                    .timestamp(LocalDateTime.now()).build();
        }
        if (cfg.requireApiKey() && !keyPresent) {
            return AiHealthReport.builder()
                    .provider(getProviderName()).model(cfg.model()).status("NOT_CONFIGURED")
                    .enabled(true).connectionStatus("NOT CONNECTED").fallbackStatus("AVAILABLE")
                    .currentResponseSource("FALLBACK").apiKeyPresent(false)
                    .message("API key is not configured.").latencyMs(0)
                    .timestamp(LocalDateTime.now()).build();
        }
        Optional<String> urlError = validateBaseUrl(cfg.baseUrl(), cfg.local());
        if (urlError.isPresent()) {
            return AiHealthReport.builder()
                    .provider(getProviderName()).model(cfg.model()).status("INVALID_CONFIG")
                    .enabled(true).connectionStatus("NOT CONNECTED").fallbackStatus("AVAILABLE")
                    .currentResponseSource("FALLBACK").apiKeyPresent(keyPresent)
                    .message(urlError.get()).latencyMs(0)
                    .timestamp(LocalDateTime.now()).build();
        }

        try {
            String modelsUrl = normalizeBaseUrl(cfg.baseUrl()) + "/models";
            HttpRequest.Builder req = HttpRequest.newBuilder()
                    .uri(URI.create(modelsUrl))
                    .timeout(Duration.ofSeconds(3))
                    .GET();
            if (keyPresent) {
                req.header("Authorization", "Bearer " + cfg.apiKey().trim());
            }
            HttpResponse<String> resp = httpClient.send(req.build(), HttpResponse.BodyHandlers.ofString());
            long latency = System.currentTimeMillis() - start;
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return AiHealthReport.builder()
                        .provider(getProviderName()).model(cfg.model()).status("CONNECTED")
                        .enabled(true).connectionStatus("CONNECTED").fallbackStatus("AVAILABLE")
                        .currentResponseSource(getProviderId()).apiKeyPresent(keyPresent)
                        .message("Endpoint reachable (HTTP " + resp.statusCode() + ").").latencyMs(latency)
                        .timestamp(LocalDateTime.now()).build();
            }
            return AiHealthReport.builder()
                    .provider(getProviderName()).model(cfg.model()).status("UNAVAILABLE")
                    .enabled(true).connectionStatus("NOT CONNECTED").fallbackStatus("AVAILABLE")
                    .currentResponseSource("FALLBACK").apiKeyPresent(keyPresent)
                    .message("Health endpoint returned HTTP " + resp.statusCode()).latencyMs(latency)
                    .timestamp(LocalDateTime.now()).build();
        } catch (Exception e) {
            long latency = System.currentTimeMillis() - start;
            return AiHealthReport.builder()
                    .provider(getProviderName()).model(cfg.model()).status("UNAVAILABLE")
                    .enabled(true).connectionStatus("NOT CONNECTED").fallbackStatus("AVAILABLE")
                    .currentResponseSource("FALLBACK").apiKeyPresent(keyPresent)
                    .message(sanitizeError("Endpoint unreachable: " + e.getClass().getSimpleName(), cfg.apiKey()))
                    .latencyMs(latency).timestamp(LocalDateTime.now()).build();
        }
    }

    private String buildRequestPayload(AiPrompt prompt, RuntimeSnapshot cfg) throws Exception {
        List<Map<String, String>> messages = new ArrayList<>();
        if (prompt.getSystemInstruction() != null && !prompt.getSystemInstruction().isBlank()) {
            messages.add(Map.of("role", "system", "content", prompt.getSystemInstruction()));
        }
        messages.add(Map.of("role", "user", "content", prompt.getUserPrompt() != null ? prompt.getUserPrompt() : ""));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", cfg.model());
        body.put("messages", messages);
        body.put("temperature", cfg.temperature());
        body.put("max_tokens", cfg.maxOutputTokens());
        if (cfg.local() && cfg.contextWindowTokens() != null && cfg.contextWindowTokens() > 0) {
            body.put("options", Map.of("num_ctx", cfg.contextWindowTokens()));
        }
        if (cfg.responseFormatJson() && !"HEALTH_CHECK".equals(prompt.getContextType())) {
            body.put("response_format", Map.of("type", "json_object"));
        }
        return objectMapper.writeValueAsString(body);
    }

    private AiProviderResponse parseSuccessResponse(String body, String correlationId, long latency, RuntimeSnapshot cfg) {
        if (body == null || body.isBlank()) {
            return failureWithLatency(correlationId, latency, "Empty response body", cfg);
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            if (!root.has("choices") || !root.get("choices").isArray() || root.get("choices").isEmpty()) {
                return failureWithLatency(correlationId, latency, "Response contains no choices", cfg);
            }
            JsonNode first = root.get("choices").get(0);
            JsonNode contentNode = first.path("message").path("content");
            if (!contentNode.isTextual() || contentNode.asText().isBlank()) {
                String finishReason = first.path("finish_reason").asText("");
                if ("length".equalsIgnoreCase(finishReason)) {
                    return failureWithLatency(correlationId, latency,
                            "Response truncated before final content (increase generation token budget)", cfg);
                }
                return failureWithLatency(correlationId, latency, "Response missing message content", cfg);
            }
            String actualModel = root.has("model") && root.get("model").isTextual()
                    ? root.get("model").asText() : cfg.model();

            return AiProviderResponse.builder()
                    .provider(getProviderName())
                    .model(actualModel)
                    .correlationId(correlationId)
                    .success(true)
                    .rawText(contentNode.asText())
                    .latencyMs(latency)
                    .build();
        } catch (Exception e) {
            return failureWithLatency(correlationId, latency, "Malformed JSON response", cfg);
        }
    }

    static Optional<String> validateBaseUrl(String rawUrl, boolean allowLocal) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return Optional.of("Base URL is not configured");
        }
        URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException e) {
            return Optional.of("Base URL is invalid");
        }
        String scheme = uri.getScheme();
        if (scheme == null || (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme))) {
            return Optional.of("Base URL must use http or https");
        }
        if (uri.getRawUserInfo() != null && !uri.getRawUserInfo().isBlank()) {
            return Optional.of("Base URL must not contain credentials");
        }
        if (uri.getRawQuery() != null && !uri.getRawQuery().isBlank()) {
            return Optional.of("Base URL must not contain query parameters");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            return Optional.of("Base URL must contain a valid host");
        }
        String lower = host.toLowerCase(Locale.ROOT);
        boolean isLoopback = "localhost".equals(lower) || "127.0.0.1".equals(lower) || "::1".equals(lower) || "[::1]".equals(lower);

        if (allowLocal) {
            if (!isLoopback) {
                return Optional.of("Local provider base URL must point to localhost or loopback address");
            }
            return Optional.empty();
        }

        if (isLoopback || lower.endsWith(".localhost") || lower.endsWith(".local")) {
            return Optional.of("Cloud provider base URL cannot target localhost or local domains");
        }
        String bareHost = (lower.startsWith("[") && lower.endsWith("]"))
                ? lower.substring(1, lower.length() - 1) : lower;
        if (bareHost.contains(":") || bareHost.matches("^\\d{1,3}(\\.\\d{1,3}){3}$")) {
            try {
                InetAddress addr = InetAddress.getByName(bareHost);
                if (!LearningResourceHttpVerifier.isPublicIpAddress(addr)) {
                    return Optional.of("Cloud provider base URL cannot target private or non-public IP addresses");
                }
            } catch (Exception e) {
                return Optional.of("Cloud provider base URL contains an invalid IP address");
            }
        }
        return Optional.empty();
    }

    private String resolveOllamaNativeChatEndpoint(String baseUrl) {
        String normalized = normalizeBaseUrl(baseUrl);
        if (normalized.endsWith("/v1")) {
            normalized = normalized.substring(0, normalized.length() - 3);
        }
        return normalized + "/api/chat";
    }

    private String buildOllamaNativePayload(
            AiPrompt prompt,
            RuntimeSnapshot cfg,
            int maxPredictTokens,
            double temperature,
            boolean forceJsonFormat) throws Exception {
        List<Map<String, String>> messages = new ArrayList<>();
        if (prompt.getSystemInstruction() != null && !prompt.getSystemInstruction().isBlank()) {
            messages.add(Map.of("role", "system", "content", prompt.getSystemInstruction()));
        }
        messages.add(Map.of("role", "user", "content", prompt.getUserPrompt() != null ? prompt.getUserPrompt() : ""));

        Map<String, Object> options = new LinkedHashMap<>();
        options.put("temperature", temperature);
        options.put("num_predict", maxPredictTokens);
        if (cfg.contextWindowTokens() != null && cfg.contextWindowTokens() > 0) {
            options.put("num_ctx", cfg.contextWindowTokens());
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", cfg.model());
        body.put("messages", messages);
        body.put("stream", false);
        body.put("think", false);
        if (forceJsonFormat && !"HEALTH_CHECK".equals(prompt.getContextType())) {
            body.put("format", "json");
        }
        body.put("options", options);
        return objectMapper.writeValueAsString(body);
    }

    private AiProviderResponse parseOllamaNativeResponse(String body, String correlationId, long latency, RuntimeSnapshot cfg) {
        if (body == null || body.isBlank()) {
            return failureWithLatency(correlationId, latency, "Empty response body", cfg);
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode contentNode = root.path("message").path("content");
            if (!contentNode.isTextual() || contentNode.asText().isBlank()) {
                String doneReason = root.path("done_reason").asText("");
                if ("length".equalsIgnoreCase(doneReason)) {
                    return failureWithLatency(correlationId, latency,
                            "Response truncated before final content (increase generation token budget)", cfg);
                }
                return failureWithLatency(correlationId, latency, "Response missing message content", cfg);
            }
            String actualModel = root.has("model") && root.get("model").isTextual()
                    ? root.get("model").asText() : cfg.model();
            return AiProviderResponse.builder()
                    .provider(getProviderName())
                    .model(actualModel)
                    .correlationId(correlationId)
                    .success(true)
                    .rawText(contentNode.asText())
                    .latencyMs(latency)
                    .build();
        } catch (Exception e) {
            return failureWithLatency(correlationId, latency, "Malformed JSON response", cfg);
        }
    }

    private String normalizeBaseUrl(String baseUrl) {
        String trimmed = baseUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    private String extractSafeError(String body, int status) {
        if (body != null && !body.isBlank()) {
            try {
                JsonNode root = objectMapper.readTree(body);
                if (root.has("error")) {
                    JsonNode err = root.get("error");
                    if (err.isTextual()) return err.asText();
                    if (err.has("message") && err.get("message").isTextual()) return err.get("message").asText();
                }
            } catch (Exception ignored) {}
        }
        return "Request failed with status " + status;
    }

    private String sanitizeError(String msg, String apiKey) {
        if (msg == null) return "Unknown provider error";
        String out = msg;
        if (apiKey != null && !apiKey.isBlank()) {
            out = out.replace(apiKey.trim(), "[REDACTED]");
        }
        return out.length() > 300 ? out.substring(0, 300) : out;
    }

    private AiProviderResponse failure(String correlationId, long start, String msg, RuntimeSnapshot cfg) {
        return failureWithLatency(correlationId, System.currentTimeMillis() - start, msg, cfg);
    }

    private AiProviderResponse failureWithLatency(String correlationId, long latency, String msg, RuntimeSnapshot cfg) {
        return AiProviderResponse.builder()
                .provider(getProviderName())
                .model(cfg.model())
                .correlationId(correlationId)
                .success(false)
                .errorMessage(sanitizeError(msg, cfg.apiKey()))
                .latencyMs(Math.max(0L, latency))
                .build();
    }

    private void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
