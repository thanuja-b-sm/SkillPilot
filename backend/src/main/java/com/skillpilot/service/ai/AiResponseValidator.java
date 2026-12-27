package com.skillpilot.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.ai.AiStructuredResponse;
import com.skillpilot.dto.ai.ResourceGuidanceContext;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class AiResponseValidator {

    private static final Logger log = LoggerFactory.getLogger(AiResponseValidator.class);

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

            // Validate URLs: Ensure AI did not hallucinate unverified URLs
            if (allowedUrls != null) {
                var matcher = URL_PATTERN.matcher(clean);
                while (matcher.find()) {
                    String foundUrl = matcher.group();
                    if (!allowedUrls.contains(foundUrl) && !foundUrl.contains("skillpilot")) {
                        log.warn("AI validation rejected: Hallucinated URL detected '{}'", foundUrl);
                        return Optional.empty();
                    }
                }
            }

            String title = root.has("title") ? root.get("title").asText() : "SkillPilot AI Guidance";
            String nextStep = root.has("nextStep") ? root.get("nextStep").asText() : "";

            List<String> keyPoints = extractStringList(root, "keyPoints");
            List<String> limitations = extractStringList(root, "limitations");
            List<String> groundedFacts = extractStringList(root, "groundedFacts");

            AiStructuredResponse response = AiStructuredResponse.builder()
                    .title(title)
                    .summary(summary)
                    .keyPoints(keyPoints)
                    .nextStep(nextStep)
                    .limitations(limitations)
                    .groundedFacts(groundedFacts)
                    .promptVersion(promptVersion)
                    .model(model)
                    .source("gemini")
                    .build();

            return Optional.of(response);
        } catch (Exception e) {
            log.warn("AI response validation/parse error: {}", e.getMessage());
            return Optional.empty();
        }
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
