package com.skillpilot.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.ai.AiStructuredResponse;
import com.skillpilot.dto.ai.ResourceGuidanceContext;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.*;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class AiResponseValidator {

    private static final Logger log = LoggerFactory.getLogger(AiResponseValidator.class);

    public static final Set<String> APPROVED_INTERNAL_HOSTS = Set.of(
            "skillpilot.app",
            "www.skillpilot.app"
    );

    private static final List<String> PROHIBITED_GUARANTEES = List.of(
            "guaranteed employment",
            "guarantee you will get hired",
            "guaranteed job",
            "100% placement",
            "guaranteed salary",
            "guarantee you will pass",
            "guaranteed to succeed"
    );

    private static final Pattern URL_PATTERN = Pattern.compile("https?://[\\w.-]+(?:\\.[\\w\\.-]+)+[/\\w\\._~:?#\\[\\]@!$&'()*+,;=.-]*");

    private final ObjectMapper objectMapper;

    public Optional<AiStructuredResponse> validateAndParse(String rawJson, String model, String promptVersion, Set<String> allowedUrls) {
        return validateAndParse(rawJson, model, promptVersion, allowedUrls, null);
    }

    public Optional<AiStructuredResponse> validateAndParse(String rawJson, String model, String promptVersion, Set<String> allowedUrls, String providerId) {
        if (rawJson == null || rawJson.isBlank()) {
            return Optional.empty();
        }

        try {
            String clean = cleanJsonFence(rawJson);
            JsonNode root = objectMapper.readTree(clean);

            if (!root.isObject()) {
                log.warn("AI validation rejected: Root is not a JSON object");
                return Optional.empty();
            }

            String summary = root.has("summary") ? root.get("summary").asText() : "";
            if (summary.isBlank() || summary.length() > 3000) {
                log.warn("AI validation rejected: Summary is empty or exceeds length bound");
                return Optional.empty();
            }

            // Check for prohibited employment guarantees
            String combinedText = root.toString().toLowerCase();
            for (String prohibited : PROHIBITED_GUARANTEES) {
                if (combinedText.contains(prohibited)) {
                    log.warn("AI validation rejected: Prohibited guarantee detected '{}'", prohibited);
                    return Optional.empty();
                }
            }

            // Validate URLs structurally: exact allowlist match or exact approved internal hostname only.
            // Broad substring matching (e.g. contains("skillpilot")) is strictly prohibited.
            if (allowedUrls != null) {
                var matcher = URL_PATTERN.matcher(clean);
                while (matcher.find()) {
                    String foundUrl = matcher.group();
                    if (!isAllowedUrl(foundUrl, allowedUrls)) {
                        log.warn("AI validation rejected: Disallowed or unverified URL detected '{}'", foundUrl);
                        return Optional.empty();
                    }
                }
            }

            String title = root.has("title") ? root.get("title").asText() : "SkillPilot AI Guidance";
            String nextStep = root.has("nextStep") ? root.get("nextStep").asText() : "";

            List<String> keyPoints = extractStringList(root, "keyPoints");
            List<String> limitations = extractStringList(root, "limitations");
            List<String> groundedFacts = extractStringList(root, "groundedFacts");

            String source = (providerId != null && !providerId.isBlank()) ? providerId.trim().toUpperCase(Locale.ROOT) : "AI_PROVIDER";
            AiStructuredResponse response = AiStructuredResponse.builder()
                    .title(title)
                    .summary(summary)
                    .keyPoints(keyPoints)
                    .nextStep(nextStep)
                    .limitations(limitations)
                    .groundedFacts(groundedFacts)
                    .promptVersion(promptVersion)
                    .model(model)
                    .source(source)
                    .build();

            return Optional.of(response);
        } catch (Exception e) {
            log.warn("AI response validation/parse error: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public boolean isAllowedUrl(String rawUrl, Set<String> allowedUrls) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return false;
        }
        if (allowedUrls != null && allowedUrls.contains(rawUrl)) {
            return isSafeHttpUri(rawUrl);
        }
        URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException e) {
            return false;
        }
        String scheme = uri.getScheme();
        if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
            return false;
        }
        if (uri.getRawUserInfo() != null && !uri.getRawUserInfo().isBlank()) {
            return false;
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            return false;
        }
        String normalizedHost = host.toLowerCase(Locale.ROOT);
        return APPROVED_INTERNAL_HOSTS.contains(normalizedHost);
    }

    private boolean isSafeHttpUri(String rawUrl) {
        try {
            URI uri = URI.create(rawUrl.trim());
            String scheme = uri.getScheme();
            if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
                return false;
            }
            if (uri.getRawUserInfo() != null && !uri.getRawUserInfo().isBlank()) {
                return false;
            }
            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                return false;
            }
            String lower = host.toLowerCase(Locale.ROOT);
            if ("localhost".equals(lower) || lower.endsWith(".localhost") || lower.endsWith(".local")) {
                return false;
            }
            // Strip IPv6 brackets if present
            String bareHost = (lower.startsWith("[") && lower.endsWith("]"))
                    ? lower.substring(1, lower.length() - 1)
                    : lower;
            // If host is an IP literal, validate strictly using LearningResourceHttpVerifier.isPublicIpAddress
            // (covers complete RFC1918 10/8, 172.16/12, 192.168/16, loopback, link-local, CGNAT, ULA, IPv4-mapped IPv6)
            if (isIpLiteral(bareHost)) {
                java.net.InetAddress addr = java.net.InetAddress.getByName(bareHost);
                return com.skillpilot.service.LearningResourceHttpVerifier.isPublicIpAddress(addr);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isIpLiteral(String bareHost) {
        if (bareHost == null || bareHost.isBlank()) return false;
        if (bareHost.contains(":")) return true; // IPv6 literal
        return bareHost.matches("^\\d{1,3}(\\.\\d{1,3}){3}$")
                || bareHost.matches("^(0x[0-9a-f]+|\\d+)$");
    }

    private List<String> extractStringList(JsonNode root, String fieldName) {
        List<String> result = new ArrayList<>();
        if (root.has(fieldName) && root.get(fieldName).isArray()) {
            root.get(fieldName).forEach(item -> {
                if (item.isTextual() && !item.asText().isBlank()) {
                    result.add(item.asText().trim());
                }
            });
        }
        return result;
    }

    public String cleanJsonFence(String text) {
        if (text == null) return "";
        String trimmed = text.trim();
        if (trimmed.startsWith("```json")) {
            trimmed = trimmed.substring(7);
        } else if (trimmed.startsWith("```")) {
            trimmed = trimmed.substring(3);
        }
        if (trimmed.endsWith("```")) {
            trimmed = trimmed.substring(0, trimmed.length() - 3);
        }
        return trimmed.trim();
    }
}
