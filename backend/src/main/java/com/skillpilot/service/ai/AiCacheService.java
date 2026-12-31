package com.skillpilot.service.ai;

import com.skillpilot.config.GeminiProperties;
import com.skillpilot.dto.ai.AiStructuredResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class AiCacheService {

    private final GeminiProperties geminiProperties;

    private static class CacheEntry {
        final AiStructuredResponse response;
        final Instant expiresAt;

        CacheEntry(AiStructuredResponse response, Instant expiresAt) {
            this.response = response;
            this.expiresAt = expiresAt;
        }
    }

    public static final int MAX_CACHE_ENTRIES = 500;

    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public String computeFingerprint(String userId, String contextJson, String useCase, String promptVersion, String model) {
        return computeFingerprint(userId, contextJson, useCase, promptVersion, "default", model);
    }

    public String computeFingerprint(String userId, String contextJson, String useCase, String promptVersion, String providerId, String model) {
        try {
            String raw = String.format("%s:%s:%s:%s:%s:%s",
                    userId != null ? userId : "anon",
                    contextJson != null ? contextJson : "",
                    useCase,
                    promptVersion,
                    providerId != null ? providerId : "default",
                    model);

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            return String.valueOf(contextJson.hashCode());
        }
    }

    public AiStructuredResponse get(String key) {
        CacheEntry entry = cache.get(key);
        if (entry != null) {
            if (Instant.now().isBefore(entry.expiresAt)) {
                return entry.response;
            } else {
                cache.remove(key);
            }
        }
        return null;
    }

    public void put(String key, AiStructuredResponse response) {
        if (key == null || response == null) return;
        Instant now = Instant.now();
        if (cache.size() >= MAX_CACHE_ENTRIES) {
            cache.entrySet().removeIf(e -> now.isAfter(e.getValue().expiresAt));
            if (cache.size() >= MAX_CACHE_ENTRIES) {
                var iter = cache.keySet().iterator();
                if (iter.hasNext()) {
                    iter.next();
                    iter.remove();
                }
            }
        }
        int ttlMinutes = geminiProperties.getCacheTtlMinutes() > 0 ? geminiProperties.getCacheTtlMinutes() : 60;
        Instant expiresAt = now.plusSeconds((long) ttlMinutes * 60);
        cache.put(key, new CacheEntry(response, expiresAt));
    }

    public void clear() {
        cache.clear();
    }

    public int size() {
        // Purge expired entries on count
        Instant now = Instant.now();
        cache.entrySet().removeIf(e -> now.isAfter(e.getValue().expiresAt));
        return cache.size();
    }
}
