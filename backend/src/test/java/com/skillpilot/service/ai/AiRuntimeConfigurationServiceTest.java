package com.skillpilot.service.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.config.AiMultiProviderProperties.ProviderSettings;
import com.skillpilot.config.GeminiProperties;
import com.skillpilot.dto.ai.AdminAiProviderTestResult;
import com.skillpilot.dto.ai.AdminAiProvidersOverviewResponse;
import com.skillpilot.dto.request.AdminAiProviderConfigRequest;
import com.skillpilot.entity.AIGenerationLog;
import com.skillpilot.repository.AIGenerationLogRepository;
import com.skillpilot.service.ai.provider.AiProviderChain;
import com.skillpilot.service.ai.provider.GeminiAiProvider;
import com.skillpilot.service.ai.provider.OpenAiCompatibleAiProvider;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class AiRuntimeConfigurationServiceTest {

    private static final String FAKE_SECRET = "sk-or-v1-SUPER_SECRET_TEST_KEY_987654";

    private ObjectMapper objectMapper;
    private AIGenerationLogRepository logRepository;
    private GeminiProperties geminiProperties;
    private GeminiAiProvider geminiProvider;
    private OpenAiCompatibleAiProvider openRouterProvider;
    private OpenAiCompatibleAiProvider ollamaProvider;
    private AiProviderChain providerChain;
    private AiRuntimeConfigurationService service;
    private HttpServer mockServer;
    private String mockBaseUrl;
    private final AtomicInteger mockStatusCode = new AtomicInteger(200);
    private volatile String mockBody = "{\"model\":\"llama3.2:3b\",\"choices\":[{\"message\":{\"content\":\"OK\"}}]}";

    @BeforeEach
    void setUp() throws IOException {
        objectMapper = new ObjectMapper();
        logRepository = mock(AIGenerationLogRepository.class);
        when(logRepository.findFirstByOrderByCreatedAtDesc())
                .thenReturn(Optional.of(AIGenerationLog.builder().source("DETERMINISTIC_FALLBACK").build()));

        geminiProperties = new GeminiProperties();
        geminiProperties.setApiKey("env-gemini-key-secret");
        geminiProperties.setModel("gemini-2.5-flash");
        geminiProperties.setEnabled(true);
        geminiProvider = new GeminiAiProvider(geminiProperties, objectMapper);

        ProviderSettings openRouterSettings = new ProviderSettings();
        openRouterSettings.setProviderId("openrouter");
        openRouterSettings.setDisplayName("OpenRouter");
        openRouterSettings.setBaseUrl("https://openrouter.ai/api/v1");
        openRouterSettings.setModel("");
        openRouterSettings.setApiKey("");
        openRouterSettings.setEnabled(false);
        openRouterSettings.setLocal(false);
        openRouterSettings.setRequireApiKey(true);
        openRouterProvider = new OpenAiCompatibleAiProvider(openRouterSettings, objectMapper);

        mockServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        int port = mockServer.getAddress().getPort();
        mockBaseUrl = "http://127.0.0.1:" + port + "/v1";
        mockServer.createContext("/api/chat", exchange -> {
            byte[] bytes = mockBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(mockStatusCode.get(), bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        mockServer.createContext("/v1/chat/completions", exchange -> {
            byte[] bytes = mockBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(mockStatusCode.get(), bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        mockServer.start();

        ProviderSettings ollamaSettings = new ProviderSettings();
        ollamaSettings.setProviderId("ollama");
        ollamaSettings.setDisplayName("Ollama (Local)");
        ollamaSettings.setBaseUrl(mockBaseUrl);
        ollamaSettings.setModel("llama3.2:3b");
        ollamaSettings.setApiKey("");
        ollamaSettings.setEnabled(true);
        ollamaSettings.setLocal(true);
        ollamaSettings.setRequireApiKey(false);
        ollamaProvider = new OpenAiCompatibleAiProvider(ollamaSettings, objectMapper);

        providerChain = new AiProviderChain(
                List.of("openrouter", "gemini", "ollama"),
                List.of(openRouterProvider, geminiProvider, ollamaProvider)
        );
        service = new AiRuntimeConfigurationService(providerChain, logRepository);
    }

    @AfterEach
    void tearDown() {
        if (mockServer != null) {
            mockServer.stop(0);
        }
    }

    @Test
    void overviewReturnsRuntimeOnlyWithoutLeakingKeys() throws Exception {
        AdminAiProvidersOverviewResponse overview = service.getProvidersOverview();
        String json = objectMapper.writeValueAsString(overview);

        assertThat(overview.getConfigurationMode()).isEqualTo("RUNTIME_ONLY");
        assertThat(overview.isGlobalAiEnabled()).isTrue();
        assertThat(overview.getGlobalStatus()).isEqualTo("READY");
        assertThat(overview.getProviderOrder()).containsExactly("openrouter", "gemini", "ollama");
        assertThat(overview.getFirstEligibleProvider()).isEqualTo("GEMINI");
        assertThat(overview.getLastActualResponseSource()).isEqualTo("DETERMINISTIC_FALLBACK");
        assertThat(overview.isFallbackActive()).isFalse();
        assertThat(json).doesNotContain("env-gemini-key-secret");
        assertThat(json).doesNotContain(FAKE_SECRET);
    }

    @Test
    void configureOpenRouterValidatesAndNeverExposesApiKey() throws Exception {
        AdminAiProviderConfigRequest req = new AdminAiProviderConfigRequest();
        req.setEnabled(true);
        req.setModel("meta-llama/llama-3.1-8b-instruct:free");
        req.setBaseUrl("https://openrouter.ai/api/v1");
        req.setApiKey(FAKE_SECRET);

        AdminAiProvidersOverviewResponse overview = service.configureProvider("openrouter", req);
        String json = objectMapper.writeValueAsString(overview);

        assertThat(json).doesNotContain(FAKE_SECRET);
        assertThat(overview.getFirstEligibleProvider()).isEqualTo("OPENROUTER");
        assertThat(openRouterProvider.isKeyConfigured()).isTrue();
        assertThat(openRouterProvider.getKeySource()).isEqualTo("RUNTIME_ONLY");
    }

    @Test
    void cloudProviderRejectsMissingKeyOrPrivateUrl() {
        AdminAiProviderConfigRequest noKey = new AdminAiProviderConfigRequest();
        noKey.setEnabled(true);
        noKey.setModel("some-model");
        assertThatThrownBy(() -> service.configureProvider("openrouter", noKey))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("API key");

        AdminAiProviderConfigRequest privateUrl = new AdminAiProviderConfigRequest();
        privateUrl.setBaseUrl("http://127.0.0.1:8080/v1");
        privateUrl.setEnabled(false);
        assertThatThrownBy(() -> service.configureProvider("openrouter", privateUrl))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("localhost");
    }

    @Test
    void localProviderAllowsLoopbackWithoutKeyAndRejectsRemoteHost() {
        AdminAiProviderConfigRequest validLocal = new AdminAiProviderConfigRequest();
        validLocal.setEnabled(true);
        validLocal.setModel("qwen2.5:3b");
        validLocal.setBaseUrl("http://localhost:11434/v1");
        AdminAiProvidersOverviewResponse overview = service.configureProvider("ollama", validLocal);
        assertThat(overview.getProviders().stream()
                .filter(p -> p.getProviderId().equals("OLLAMA"))
                .findFirst().orElseThrow().isEligible()).isTrue();

        AdminAiProviderConfigRequest remoteHost = new AdminAiProviderConfigRequest();
        remoteHost.setBaseUrl("https://example.com/v1");
        assertThatThrownBy(() -> service.configureProvider("ollama", remoteHost))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("localhost or loopback");
    }

    @Test
    void geminiPreservesEnvKeyAndRejectsRuntimeOverwrite() {
        AdminAiProviderConfigRequest overwrite = new AdminAiProviderConfigRequest();
        overwrite.setApiKey("bad-override-key");
        assertThatThrownBy(() -> service.configureProvider("gemini", overwrite))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("GEMINI_API_KEY");
        assertThat(geminiProperties.getApiKey()).isEqualTo("env-gemini-key-secret");

        AdminAiProviderConfigRequest changeUrl = new AdminAiProviderConfigRequest();
        changeUrl.setBaseUrl("https://example.com");
        assertThatThrownBy(() -> service.configureProvider("gemini", changeUrl))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void orderUpdateValidatesAllowlistAndDuplicates() {
        AdminAiProvidersOverviewResponse updated = service.updateProviderOrder(List.of("ollama", "openrouter", "gemini"));
        assertThat(updated.getProviderOrder()).containsExactly("ollama", "openrouter", "gemini");
        assertThat(updated.getFirstEligibleProvider()).isEqualTo("OLLAMA");

        assertThatThrownBy(() -> service.updateProviderOrder(List.of("unknown", "gemini")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown");

        assertThatThrownBy(() -> service.updateProviderOrder(List.of("gemini", "gemini")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Duplicate");
    }

    @Test
    void testConnectionClassifiesStatusesWithoutLoggingToStudentHistory() {
        // CONNECTED
        mockStatusCode.set(200);
        mockBody = "{\"model\":\"llama3.2:3b\",\"message\":{\"content\":\"OK\"},\"done_reason\":\"stop\"}";
        AdminAiProviderTestResult ok = service.testProviderConnection("ollama");
        assertThat(ok.getStatus()).isEqualTo("CONNECTED");

        // INVALID_CREDENTIALS + secret key redaction when key is configured
        ProviderSettings keyedLocalSettings = new ProviderSettings();
        keyedLocalSettings.setProviderId("keyed-local");
        keyedLocalSettings.setDisplayName("Keyed Local");
        keyedLocalSettings.setBaseUrl(mockBaseUrl);
        keyedLocalSettings.setModel("llama3.2:3b");
        keyedLocalSettings.setApiKey(FAKE_SECRET);
        keyedLocalSettings.setEnabled(true);
        keyedLocalSettings.setLocal(true);
        keyedLocalSettings.setRequireApiKey(true);
        OpenAiCompatibleAiProvider keyedLocal = new OpenAiCompatibleAiProvider(keyedLocalSettings, objectMapper);
        mockStatusCode.set(401);
        mockBody = "{\"error\":{\"message\":\"Invalid key " + FAKE_SECRET + "\"}}";
        AdminAiProviderTestResult authFail = keyedLocal.testConnection();
        assertThat(authFail.getStatus()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(authFail.getMessage()).doesNotContain(FAKE_SECRET);
        assertThat(authFail.getMessage()).contains("[REDACTED]");

        // MODEL_UNAVAILABLE
        mockStatusCode.set(404);
        mockBody = "{\"error\":{\"message\":\"model not found\"}}";
        assertThat(service.testProviderConnection("ollama").getStatus()).isEqualTo("MODEL_UNAVAILABLE");

        // RATE_LIMITED
        mockStatusCode.set(429);
        mockBody = "{\"error\":{\"message\":\"rate limit exceeded\"}}";
        assertThat(service.testProviderConnection("ollama").getStatus()).isEqualTo("RATE_LIMITED");

        // PROVIDER_UNAVAILABLE
        mockStatusCode.set(503);
        mockBody = "{\"error\":{\"message\":\"service unavailable\"}}";
        assertThat(service.testProviderConnection("ollama").getStatus()).isEqualTo("PROVIDER_UNAVAILABLE");

        // Testing failure never disables other providers or writes to AIGenerationLog
        assertThat(geminiProvider.isEnabled()).isTrue();
        verify(logRepository, never()).save(any());
    }

    @Test
    void concurrentOrderUpdatesAndReadsAreThreadSafe() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch latch = new CountDownLatch(20);
        for (int i = 0; i < 20; i++) {
            final int idx = i;
            pool.submit(() -> {
                try {
                    if (idx % 2 == 0) {
                        service.updateProviderOrder(List.of("ollama", "gemini", "openrouter"));
                    } else {
                        service.updateProviderOrder(List.of("openrouter", "ollama", "gemini"));
                    }
                    assertThat(service.getProvidersOverview().getProviders()).hasSize(3);
                } finally {
                    latch.countDown();
                }
            });
        }
        latch.await();
        pool.shutdownNow();
    }

    @Test
    void localProviderTokenBudgetAndContextWindowValidation() {
        AdminAiProviderConfigRequest req = new AdminAiProviderConfigRequest();
        req.setEnabled(true);
        req.setModel("qwen3:4b");
        req.setBaseUrl("http://localhost:11434/v1");
        req.setTimeoutMs(120000);
        req.setMaxOutputTokens(2048);
        req.setContextWindowTokens(8192);

        AdminAiProvidersOverviewResponse overview = service.configureProvider("ollama", req);
        var ollama = overview.getProviders().stream()
                .filter(p -> p.getProviderId().equals("OLLAMA")).findFirst().orElseThrow();
        assertThat(ollama.getTimeoutMs()).isEqualTo(120000);
        assertThat(ollama.getMaxOutputTokens()).isEqualTo(2048);
        assertThat(ollama.getContextWindowTokens()).isEqualTo(8192);

        // OpenRouter budget/timeout remain independent
        assertThat(openRouterProvider.getMaxOutputTokens()).isEqualTo(1500);
    }

    @Test
    void idleShutdownDisablesGlobalOnlyAndPreservesProviders() throws Exception {
        assertThatThrownBy(() -> service.configureIdleShutdown(true, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("1 minute");

        AdminAiProvidersOverviewResponse cfg = service.configureIdleShutdown(true, 2, 30);
        assertThat(cfg.isIdleShutdownEnabled()).isTrue();
        assertThat(cfg.getIdleShutdownHours()).isEqualTo(2);
        assertThat(cfg.getIdleShutdownMinutes()).isEqualTo(30);
        assertThat(cfg.getIdleShutdownTimeoutMinutes()).isEqualTo(150L);

        // Stale generation is ignored
        long staleGen = service.currentTimerGenerationForTest() - 1;
        service.handleIdleTimerFired(staleGen);
        assertThat(service.isGlobalAiEnabled()).isTrue();

        // Active request prevents shutdown even on matching generation
        service.onRequestStart();
        long duringGen = service.currentTimerGenerationForTest();
        service.handleIdleTimerFired(duringGen);
        assertThat(service.isGlobalAiEnabled()).isTrue();
        service.onRequestEnd();

        // Real expiration disables global switch without touching provider flags or order
        long activeGen = service.currentTimerGenerationForTest();
        service.handleIdleTimerFired(activeGen);
        assertThat(service.isGlobalAiEnabled()).isFalse();
        assertThat(service.getProvidersOverview().getGlobalDisabledReason())
                .contains("2 hours and 30 minutes");
        assertThat(ollamaProvider.isEnabled()).isTrue();
        assertThat(geminiProvider.isEnabled()).isTrue();
        assertThat(providerChain.getProviderOrder()).containsExactly("openrouter", "gemini", "ollama");

        // Manual re-enable clears reason
        AdminAiProvidersOverviewResponse reenabled = service.setGlobalAiEnabled(true);
        assertThat(reenabled.isGlobalAiEnabled()).isTrue();
        assertThat(reenabled.getGlobalDisabledReason()).isNull();
    }

    @Test
    void idleTimerSchedulesAndResetsCleanly() throws Exception {
        service.configureIdleShutdown(true, 0, 1);
        service.scheduleIdleShutdownDelayMsForTest(80);
        Thread.sleep(200);
        assertThat(service.isGlobalAiEnabled()).isFalse();
        service.shutdownScheduler();
    }
}
