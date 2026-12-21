package com.skillpilot.service.analytics;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

@Slf4j
@Component
public class PrivacySanitizer {

    private final ObjectMapper objectMapper;

    // Strict prohibited keys that must NEVER enter product analytics
    private static final Set<String> PROHIBITED_KEYS = Set.of(
            "password", "passwordhash", "secret", "token", "jwt", "apikey", "api_key",
            "otp", "code", "ticketbody", "ticket_body", "message", "replytext", "reply_text",
            "adminnote", "admin_notes", "prompt", "userprompt", "user_prompt", "systemprompt",
            "system_prompt", "emailcontent", "body"
    );

    public PrivacySanitizer(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Sanitizes properties JSON by stripping disallowed keys, truncating overly large fields,
     * and rejecting payload bloat.
     */
    public String sanitizePropertiesJson(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return null;
        }

        try {
            Map<String, Object> map = objectMapper.readValue(rawJson, new TypeReference<Map<String, Object>>() {});
            Map<String, Object> sanitized = sanitizeMap(map);
            return objectMapper.writeValueAsString(sanitized);
        } catch (Exception e) {
            log.warn("Failed to parse analytics properties JSON for sanitization. Returning safe empty map.");
            return "{}";
        }
    }

    public Map<String, Object> sanitizeMap(Map<String, Object> input) {
        if (input == null) return Collections.emptyMap();

        Map<String, Object> sanitized = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : input.entrySet()) {
            String key = entry.getKey();
            if (key == null) continue;

            String normalizedKey = key.toLowerCase().replaceAll("[^a-z0-9]", "");
            if (PROHIBITED_KEYS.contains(normalizedKey)) {
                log.debug("PrivacySanitizer stripped prohibited key from analytics payload: {}", key);
                continue;
            }

            Object val = entry.getValue();
            if (val == null) {
                continue;
            }

            if (val instanceof String str) {
                // Bounds string length to 256 chars to prevent raw payload dumping
                sanitized.put(key, str.length() > 256 ? str.substring(0, 256) + "..." : str);
            } else if (val instanceof Number || val instanceof Boolean) {
                sanitized.put(key, val);
            } else if (val instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> nested = (Map<String, Object>) val;
                sanitized.put(key, sanitizeMap(nested));
            } else if (val instanceof Collection<?> col) {
                List<Object> list = new ArrayList<>();
                for (Object item : col) {
                    if (item instanceof String s) {
                        list.add(s.length() > 64 ? s.substring(0, 64) : s);
                    } else if (item instanceof Number || item instanceof Boolean) {
                        list.add(item);
                    }
                    if (list.size() >= 20) break; // Limit array size
                }
                sanitized.put(key, list);
            }
        }
        return sanitized;
    }
}
