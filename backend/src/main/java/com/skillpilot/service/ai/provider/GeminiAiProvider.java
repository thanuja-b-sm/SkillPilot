package com.skillpilot.service.ai.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.genai.Client;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.skillpilot.config.GeminiProperties;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Component
@RequiredArgsConstructor
public class GeminiAiProvider implements AiProvider {

    private static final Logger log = LoggerFactory.getLogger(GeminiAiProvider.class);
    private static final String INTERACTIONS_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/interactions";
    private static final String MODELS_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models";

    private final GeminiProperties properties;
    private final ObjectMapper objectMapper;

    @Override
    public String getProviderName() {
        return "gemini";
    }

    @Override
    public String getModel() {
        return properties.getModel();
    }

    @Override
    public boolean isEnabled() {
        return properties.isEnabled();
    }

    @Override
    public void setEnabled(boolean enabled) {
        properties.setEnabled(enabled);
    }

    @Override
    public void setModel(String model) {
        if (model != null && !model.isBlank()) {
            properties.setModel(model.trim());
        }
    }

    @Override
    public AiProviderResponse generate(AiPrompt prompt) {
        String correlationId = UUID.randomUUID().toString();
        long start = System.currentTimeMillis();

        if (!properties.isEnabled()) {
            return AiProviderResponse.builder()
                    .provider(getProviderName())
                    .model(getModel())
                    .correlationId(correlationId)
                    .success(false)
                    .errorMessage("AI provider is disabled by configuration or administrator")
                    .latencyMs(0)
                    .build();
        }

        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            return AiProviderResponse.builder()
                    .provider(getProviderName())
                    .model(getModel())
                    .correlationId(correlationId)
                    .success(false)
                    .errorMessage("Gemini API key is not configured")
                    .latencyMs(0)
                    .build();
        }

        // PRIMARY PATH: Official Google GenAI SDK -> generateContent -> Gemini
        // (Interactions API is bypassed and marked unavailable for this project)
        try {
            AiProviderResponse sdkResponse = callOfficialGenAiSdk(prompt, correlationId, start);
            if (sdkResponse != null && sdkResponse.isSuccess()) {
                return sdkResponse;
            }
            if (sdkResponse != null) {
                // Return authoritative provider error (e.g. 429 quota, 403 denied) directly
                return sdkResponse;
            }
        } catch (Exception e) {
            log.warn("Official Google GenAI SDK execution failed [correlationId={}]: {}", correlationId, e.getMessage());
        }

        // Secondary fallback: Direct HTTP generateContent ONLY if SDK encountered internal client initialization error
        try {
            return callGenerateContentApi(prompt, correlationId, start);
        } catch (Exception e) {
            long latency = System.currentTimeMillis() - start;
            log.warn("Gemini API generation failed entirely [correlationId={}]: {}", correlationId, e.getMessage());
            return AiProviderResponse.builder()
                    .provider(getProviderName())
                    .model(getModel())
                    .correlationId(correlationId)
                    .success(false)
                    .errorMessage("Gemini provider error: " + e.getMessage())
                    .latencyMs(latency)
                    .build();
        }
    }

    private AiProviderResponse callInteractionsApi(AiPrompt prompt, String correlationId, long start) {
        try {
            int timeout = properties.getTimeoutMs() > 0 ? properties.getTimeoutMs() : 15000;
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofMillis(timeout))
                    .build();

            String url = INTERACTIONS_BASE_URL + "?key=" + properties.getApiKey();

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", properties.getModel());
            
            // Build input text with system instruction
            String combinedInput = (prompt.getSystemInstruction() != null && !prompt.getSystemInstruction().isBlank())
                    ? "SYSTEM INSTRUCTION:\n" + prompt.getSystemInstruction() + "\n\nUSER REQUEST:\n" + prompt.getUserPrompt()
                    : prompt.getUserPrompt();
            requestBody.put("input", combinedInput);

            Map<String, Object> config = Map.of(
                    "temperature", properties.getTemperature(),
                    "maxOutputTokens", properties.getMaxOutputTokens(),
                    "responseMimeType", "application/json"
            );
            requestBody.put("generationConfig", config);

            String jsonPayload = objectMapper.writeValueAsString(requestBody);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofMillis(timeout))
                    .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            long latency = System.currentTimeMillis() - start;

            if (response.statusCode() == 200) {
                JsonNode root = objectMapper.readTree(response.body());
                String text = extractTextFromInteractionsResponse(root);
                if (text != null && !text.isBlank()) {
                    return AiProviderResponse.builder()
                            .provider(getProviderName())
                            .model(getModel())
                            .correlationId(correlationId)
                            .success(true)
                            .rawText(text)
                            .latencyMs(latency)
                            .build();
                }
            } else {
                String errorMsg = extractErrorMessage(response.body(), response.statusCode());
                log.warn("Gemini Interactions API HTTP {}: {}", response.statusCode(), errorMsg);
                return AiProviderResponse.builder()
                        .provider(getProviderName())
                        .model(getModel())
                        .correlationId(correlationId)
                        .success(false)
                        .errorMessage(errorMsg)
                        .latencyMs(latency)
                        .build();
            }
        } catch (Exception e) {
            log.debug("Interactions API call exception: {}", e.getMessage());
        }
        return null;
    }

    private AiProviderResponse callOfficialGenAiSdk(AiPrompt prompt, String correlationId, long start) {
        try {
            // Instantiate Client using official Google GenAI Java SDK
            Client client = Client.builder()
                    .apiKey(properties.getApiKey())
                    .build();

            GenerateContentConfig.Builder configBuilder = GenerateContentConfig.builder()
                    .temperature((float) properties.getTemperature())
                    .maxOutputTokens(properties.getMaxOutputTokens());

            if (!"HEALTH_CHECK".equals(prompt.getContextType())) {
                configBuilder.responseMimeType("application/json");
            }

            GenerateContentConfig config = configBuilder.build();

            String fullPrompt = (prompt.getSystemInstruction() != null && !prompt.getSystemInstruction().isBlank())
                    ? prompt.getSystemInstruction() + "\n\n" + prompt.getUserPrompt()
                    : prompt.getUserPrompt();

            GenerateContentResponse response = client.models.generateContent(properties.getModel(), fullPrompt, config);
            long latency = System.currentTimeMillis() - start;

            if (response != null && response.text() != null && !response.text().isBlank()) {
                return AiProviderResponse.builder()
                        .provider(getProviderName())
                        .model(getModel())
                        .correlationId(correlationId)
                        .success(true)
                        .rawText(response.text())
                        .latencyMs(latency)
                        .build();
            }
        } catch (Exception e) {
            log.warn("Official Google GenAI SDK call failed: {}", e.getMessage());
            String errorMsg = e.getMessage() != null ? e.getMessage() : "SDK generation error";
            return AiProviderResponse.builder()
                    .provider(getProviderName())
                    .model(getModel())
                    .correlationId(correlationId)
                    .success(false)
                    .errorMessage(errorMsg)
                    .latencyMs(System.currentTimeMillis() - start)
                    .build();
        }
        return null;
    }

    private AiProviderResponse callGenerateContentApi(AiPrompt prompt, String correlationId, long start) {
        try {
            int timeout = properties.getTimeoutMs() > 0 ? properties.getTimeoutMs() : 15000;
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofMillis(timeout))
                    .build();

            String uri = String.format("%s/%s:generateContent?key=%s",
                    MODELS_BASE_URL, properties.getModel(), properties.getApiKey());

            Map<String, Object> systemPart = Map.of("text", prompt.getSystemInstruction() != null ? prompt.getSystemInstruction() : "");
            Map<String, Object> systemInstruction = Map.of("parts", List.of(systemPart));

            Map<String, Object> userPart = Map.of("text", prompt.getUserPrompt());
            Map<String, Object> content = Map.of("parts", List.of(userPart));

            Map<String, Object> config = Map.of(
                    "temperature", properties.getTemperature(),
                    "maxOutputTokens", properties.getMaxOutputTokens(),
                    "responseMimeType", "application/json"
            );

            Map<String, Object> requestBodyMap = Map.of(
                    "systemInstruction", systemInstruction,
                    "contents", List.of(content),
                    "generationConfig", config
            );

            String requestBodyJson = objectMapper.writeValueAsString(requestBodyMap);

            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(uri))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofMillis(timeout))
                    .POST(HttpRequest.BodyPublishers.ofString(requestBodyJson))
                    .build();

            HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            long latency = System.currentTimeMillis() - start;

            if (response.statusCode() == 200) {
                JsonNode root = objectMapper.readTree(response.body());
                if (root.has("candidates") && root.get("candidates").isArray() && root.get("candidates").size() > 0) {
                    JsonNode cand = root.get("candidates").get(0);
                    if (cand.has("content") && cand.get("content").has("parts") && cand.get("content").get("parts").isArray()) {
                        JsonNode parts = cand.get("content").get("parts");
                        if (parts.size() > 0 && parts.get(0).has("text")) {
                            return AiProviderResponse.builder()
                                    .provider(getProviderName())
                                    .model(getModel())
                                    .correlationId(correlationId)
                                    .success(true)
                                    .rawText(parts.get(0).get("text").asText())
                                    .latencyMs(latency)
                                    .build();
                        }
                    }
                }
            }

            String errorMsg = extractErrorMessage(response.body(), response.statusCode());
            log.warn("Gemini generateContent API HTTP {}: {}", response.statusCode(), errorMsg);
            return AiProviderResponse.builder()
                    .provider(getProviderName())
                    .model(getModel())
                    .correlationId(correlationId)
                    .success(false)
                    .errorMessage(errorMsg)
                    .latencyMs(latency)
                    .build();
        } catch (Exception e) {
            long latency = System.currentTimeMillis() - start;
            return AiProviderResponse.builder()
                    .provider(getProviderName())
                    .model(getModel())
                    .correlationId(correlationId)
                    .success(false)
                    .errorMessage("Connection error: " + e.getMessage())
                    .latencyMs(latency)
                    .build();
        }
    }

    @Override
    public AiHealthReport checkHealth() {
        long start = System.currentTimeMillis();

        if (!properties.isEnabled()) {
            return AiHealthReport.builder()
                    .provider(getProviderName())
                    .model(getModel())
                    .status("DISABLED")
                    .enabled(false)
                    .connectionStatus("NOT CONNECTED")
                    .fallbackStatus("AVAILABLE")
                    .currentResponseSource("FALLBACK")
                    .apiKeyPresent(isKeyConfigured())
                    .apiKeyLength(getKeyLength())
                    .message("AI features are disabled by admin configuration. Fallback rule engine is active.")
                    .latencyMs(0)
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        if (!isKeyConfigured()) {
            return AiHealthReport.builder()
                    .provider(getProviderName())
                    .model(getModel())
                    .status("FALLBACK_ONLY")
                    .enabled(true)
                    .connectionStatus("NOT CONNECTED")
                    .fallbackStatus("AVAILABLE")
                    .currentResponseSource("FALLBACK")
                    .apiKeyPresent(false)
                    .apiKeyLength(0)
                    .message("GEMINI_API_KEY environment variable is not configured. Fallback rule engine is active.")
                    .latencyMs(0)
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        try {
            // Admin connection test uses the exact primary path: official Google GenAI SDK -> generateContent
            AiPrompt testPrompt = AiPrompt.builder()
                    .systemInstruction("Respond strictly in valid text format.")
                    .userPrompt("Reply with exactly: GEMINI_LIVE_OK")
                    .promptVersion("health-check-v1")
                    .contextType("HEALTH_CHECK")
                    .build();

            AiProviderResponse testGen = generate(testPrompt);
            long latency = System.currentTimeMillis() - start;

            if (testGen != null && testGen.isSuccess()) {
                return AiHealthReport.builder()
                        .provider(getProviderName())
                        .model(getModel())
                        .status("GEMINI_CONNECTED")
                        .enabled(true)
                        .connectionStatus("CONNECTED")
                        .fallbackStatus("AVAILABLE")
                        .currentResponseSource("GEMINI")
                        .apiKeyPresent(isKeyConfigured())
                        .apiKeyLength(getKeyLength())
                        .message("Real Gemini connection healthy and responding: " + testGen.getRawText())
                        .latencyMs(testGen.getLatencyMs())
                        .timestamp(LocalDateTime.now())
                        .build();
            } else {
                String errorMsg = testGen != null ? testGen.getErrorMessage() : "Unknown generation error";
                String diagStatus = classifyStatus(errorMsg, 0);
                return AiHealthReport.builder()
                        .provider(getProviderName())
                        .model(getModel())
                        .status(diagStatus)
                        .enabled(true)
                        .connectionStatus("NOT CONNECTED")
                        .fallbackStatus("AVAILABLE")
                        .currentResponseSource("FALLBACK")
                        .apiKeyPresent(isKeyConfigured())
                        .apiKeyLength(getKeyLength())
                        .message(errorMsg)
                        .latencyMs(latency)
                        .timestamp(LocalDateTime.now())
                        .build();
            }
        } catch (Exception e) {
            long latency = System.currentTimeMillis() - start;
            return AiHealthReport.builder()
                    .provider(getProviderName())
                    .model(getModel())
                    .status("GEMINI_UNAVAILABLE")
                    .enabled(true)
                    .connectionStatus("NOT CONNECTED")
                    .fallbackStatus("AVAILABLE")
                    .currentResponseSource("FALLBACK")
                    .apiKeyPresent(isKeyConfigured())
                    .apiKeyLength(getKeyLength())
                    .message("Connectivity error: " + e.getMessage())
                    .latencyMs(latency)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    public boolean isKeyConfigured() {
        return properties.getApiKey() != null && !properties.getApiKey().isBlank();
    }

    public int getKeyLength() {
        return isKeyConfigured() ? properties.getApiKey().length() : 0;
    }

    private String classifyStatus(String errorMessage, int statusCode) {
        if (errorMessage == null) errorMessage = "";
        String lower = errorMessage.toLowerCase();
        if (statusCode == 429 || lower.contains("quota") || lower.contains("resource_exhausted") || lower.contains("rate-limit") || lower.contains("exceeded your current quota")) {
            return "GEMINI_QUOTA_ERROR";
        }
        if (statusCode == 403 || lower.contains("denied access") || lower.contains("permission_denied") || lower.contains("permission denied")) {
            return "GEMINI_PROJECT_DENIED";
        }
        if (statusCode == 400 || statusCode == 401 || lower.contains("api key not valid") || lower.contains("unauthenticated") || lower.contains("invalid api key")) {
            return "GEMINI_AUTH_ERROR";
        }
        if (statusCode == 404 || lower.contains("not found") || lower.contains("not_found") || lower.contains("no longer available")) {
            return "GEMINI_MODEL_ERROR";
        }
        return "GEMINI_UNAVAILABLE";
    }

    private String extractTextFromInteractionsResponse(JsonNode root) {
        if (root.has("output") && root.get("output").isTextual()) {
            return root.get("output").asText();
        }
        if (root.has("outputText") && root.get("outputText").isTextual()) {
            return root.get("outputText").asText();
        }
        if (root.has("response") && root.get("response").isTextual()) {
            return root.get("response").asText();
        }
        return root.toString();
    }

    private String extractErrorMessage(String body, int statusCode) {
        if (body != null && !body.isBlank()) {
            try {
                JsonNode node = objectMapper.readTree(body);
                if (node.has("error")) {
                    JsonNode errorNode = node.get("error");
                    if (errorNode.has("message")) {
                        return errorNode.get("message").asText();
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return "HTTP error " + statusCode;
    }

    private boolean isPermissionOrAuthError(String errorMessage) {
        if (errorMessage == null) return false;
        String lower = errorMessage.toLowerCase();
        return lower.contains("denied access") || lower.contains("permission_denied")
                || lower.contains("api key not valid") || lower.contains("unauthenticated");
    }
}
