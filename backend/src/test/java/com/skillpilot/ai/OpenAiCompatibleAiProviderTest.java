package com.skillpilot.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.config.AiMultiProviderProperties.ProviderSettings;
import com.skillpilot.service.ai.provider.AiPrompt;
import com.skillpilot.service.ai.provider.OpenAiCompatibleAiProvider;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class OpenAiCompatibleAiProviderTest {

    private HttpServer server;
    private String baseUrl;
    private final ObjectMapper mapper = new ObjectMapper();
    private final AtomicInteger hitCount = new AtomicInteger();
    private final AtomicReference<String> lastAuth = new AtomicReference<>();
    private final AtomicReference<String> lastReferer = new AtomicReference<>();
    private final AtomicReference<String> lastTitle = new AtomicReference<>();
    private final AtomicReference<String> lastBody = new AtomicReference<>();
    private volatile int responseStatus = 200;
    private volatile String responseBody = "{\"choices\":[{\"message\":{\"content\":\"{\\\"title\\\":\\\"Ok\\\",\\\"summary\\\":\\\"Valid summary.\\\"}\"}}],\"usage\":{\"total_tokens\":42}}";
    private volatile long delayMs = 0;

    @BeforeEach
    void startServer() throws IOException {
        hitCount.set(0);
        lastAuth.set(null);
        lastReferer.set(null);
        lastTitle.set(null);
        lastBody.set(null);
        responseStatus = 200;
        delayMs = 0;

        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        int port = server.getAddress().getPort();
        baseUrl = "http://127.0.0.1:" + port + "/v1";

        com.sun.net.httpserver.HttpHandler handler = exchange -> {
            hitCount.incrementAndGet();
            lastAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            lastReferer.set(exchange.getRequestHeaders().getFirst("HTTP-Referer"));
            lastTitle.set(exchange.getRequestHeaders().getFirst("X-Title"));
            lastBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            if (delayMs > 0) {
                try { Thread.sleep(delayMs); } catch (InterruptedException ignored) {}
            }
            byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(responseStatus, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        };
        server.createContext("/api/chat", handler);
        server.createContext("/v1/chat/completions", handler);
        server.start();
    }

    @AfterEach
    void stopServer() {
        if (server != null) server.stop(0);
    }

    private ProviderSettings settings(String key, boolean local, boolean requireKey) {
        ProviderSettings s = new ProviderSettings();
        s.setProviderId(local ? "ollama" : "openrouter");
        s.setDisplayName(local ? "Ollama (Local)" : "OpenRouter");
        s.setBaseUrl(baseUrl);
        s.setApiKey(key);
        s.setModel("test-model");
        s.setEnabled(true);
        s.setLocal(local);
        s.setRequireApiKey(requireKey);
        s.setTimeoutMs(1500);
        s.setHttpReferer("https://skillpilot.app");
        s.setXTitle("SkillPilot");
        return s;
    }

    private AiPrompt prompt() {
        return AiPrompt.builder()
                .systemInstruction("Stay grounded.")
                .userPrompt("Explain fit.")
                .promptVersion("career-explanation-v1")
                .contextType("CAREER_EXPLANATION")
                .build();
    }

    @Test
    void successfulResponseWithHeadersAndRequestPayload() {
        responseBody = "{\"model\":\"test-model\",\"message\":{\"content\":\"{\\\"title\\\":\\\"Ok\\\",\\\"summary\\\":\\\"Valid summary.\\\"}\"},\"done_reason\":\"stop\"}";
        var provider = new OpenAiCompatibleAiProvider(settings("sk-secret-123", true, true), mapper);
        var resp = provider.generate(prompt());

        assertThat(resp.isSuccess()).isTrue();
        assertThat(resp.getRawText()).contains("Valid summary.");
        assertThat(lastAuth.get()).isEqualTo("Bearer sk-secret-123");
        assertThat(lastReferer.get()).isEqualTo("https://skillpilot.app");
        assertThat(lastTitle.get()).isEqualTo("SkillPilot");
        assertThat(lastBody.get()).contains("\"role\":\"system\"");
        assertThat(lastBody.get()).contains("\"role\":\"user\"");
        assertThat(lastBody.get()).contains("\"model\":\"test-model\"");
        assertThat(lastBody.get()).contains("\"think\":false");
        assertThat(lastBody.get()).contains("\"format\":\"json\"");
        assertThat(lastBody.get()).contains("\"stream\":false");
    }

    @Test
    void missingApiKeyRejectedWithoutNetworkCallWhenRequired() {
        var provider = new OpenAiCompatibleAiProvider(settings("", true, true), mapper);
        var resp = provider.generate(prompt());
        assertThat(resp.isSuccess()).isFalse();
        assertThat(resp.getErrorMessage()).contains("API key");
        assertThat(hitCount.get()).isEqualTo(0);
    }

    @Test
    void cloudProviderBlocksLocalhostSsrf() {
        var provider = new OpenAiCompatibleAiProvider(settings("sk-secret", false, true), mapper);
        var resp = provider.generate(prompt());
        assertThat(resp.isSuccess()).isFalse();
        assertThat(resp.getErrorMessage()).contains("localhost");
        assertThat(resp.getErrorMessage()).doesNotContain("sk-secret");
        assertThat(hitCount.get()).isEqualTo(0);
    }

    @Test
    void apiKeyNeverAppearsInErrorMessageOnFailure() {
        responseStatus = 401;
        responseBody = "{\"error\":{\"message\":\"Bad key sk-super-secret-xyz\"}}";
        var provider = new OpenAiCompatibleAiProvider(settings("sk-super-secret-xyz", true, true), mapper);
        var resp = provider.generate(prompt());
        assertThat(resp.isSuccess()).isFalse();
        assertThat(resp.getErrorMessage()).doesNotContain("sk-super-secret-xyz");
        assertThat(resp.getErrorMessage()).contains("[REDACTED]");
        assertThat(hitCount.get()).isEqualTo(1); // no retry on 401
    }

    @Test
    void http400And403DoNotRetry() {
        var provider = new OpenAiCompatibleAiProvider(settings("sk-k", true, true), mapper);
        for (int code : new int[]{400, 403}) {
            hitCount.set(0);
            responseStatus = code;
            responseBody = "{\"error\":{\"message\":\"err\"}}";
            var resp = provider.generate(prompt());
            assertThat(resp.isSuccess()).isFalse();
            assertThat(resp.getErrorMessage()).contains("HTTP " + code);
            assertThat(hitCount.get()).isEqualTo(1);
        }
    }

    @Test
    void http429And500PerformSingleBoundedRetry() {
        var provider = new OpenAiCompatibleAiProvider(settings("sk-k", true, true), mapper);
        for (int code : new int[]{429, 500}) {
            hitCount.set(0);
            responseStatus = code;
            responseBody = "{\"error\":{\"message\":\"transient\"}}";
            var resp = provider.generate(prompt());
            assertThat(resp.isSuccess()).isFalse();
            assertThat(hitCount.get()).isEqualTo(2); // 1 initial + 1 bounded retry
        }
    }

    @Test
    void timeoutFailsCleanlyWithoutRetry() {
        delayMs = 2000;
        var s = settings("", true, false);
        s.setTimeoutMs(300);
        var provider = new OpenAiCompatibleAiProvider(s, mapper);
        var resp = provider.generate(prompt());
        assertThat(resp.isSuccess()).isFalse();
        assertThat(resp.getErrorMessage()).contains("timed out");
        assertThat(hitCount.get()).isEqualTo(1);
    }

    @Test
    void handlesMalformedEmptyMissingContentAndMissingUsage() {
        var provider = new OpenAiCompatibleAiProvider(settings("", true, false), mapper);

        // Malformed JSON
        responseBody = "{not-json";
        assertThat(provider.generate(prompt()).isSuccess()).isFalse();

        // Empty choices
        responseBody = "{\"choices\":[]}";
        assertThat(provider.generate(prompt()).isSuccess()).isFalse();

        // Missing message content
        responseBody = "{\"choices\":[{\"message\":{}}]}";
        assertThat(provider.generate(prompt()).isSuccess()).isFalse();

        // Unexpected structure
        responseBody = "{\"unexpected\":123}";
        assertThat(provider.generate(prompt()).isSuccess()).isFalse();

        // Valid response without usage metadata
        responseBody = "{\"message\":{\"content\":\"{\\\"summary\\\":\\\"No usage ok.\\\"}\"},\"done_reason\":\"stop\"}";
        var ok = provider.generate(prompt());
        assertThat(ok.isSuccess()).isTrue();
        assertThat(ok.getRawText()).contains("No usage ok.");
    }

    @Test
    void truncationWithEmptyContentReturnsClearDiagnostic() {
        var s = settings("", true, false);
        s.setContextWindowTokens(8192);
        var provider = new OpenAiCompatibleAiProvider(s, mapper);
        responseBody = "{\"done_reason\":\"length\",\"message\":{\"content\":\"\",\"thinking\":\"thinking...\"}}";

        var resp = provider.generate(prompt());
        assertThat(resp.isSuccess()).isFalse();
        assertThat(resp.getErrorMessage()).contains("truncated");
        assertThat(lastBody.get()).contains("\"num_ctx\":8192");
        assertThat(lastBody.get()).contains("\"think\":false");
    }
}
