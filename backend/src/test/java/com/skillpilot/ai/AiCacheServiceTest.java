package com.skillpilot.ai;

import com.skillpilot.config.GeminiProperties;
import com.skillpilot.dto.ai.AiStructuredResponse;
import com.skillpilot.service.ai.AiCacheService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AiCacheServiceTest {

    private AiCacheService cacheService;
    private GeminiProperties properties;

    @BeforeEach
    void setUp() {
        properties = new GeminiProperties();
        properties.setCacheTtlMinutes(60);
        cacheService = new AiCacheService(properties);
    }

    @Test
    @DisplayName("Fingerprint changes when context or model changes")
    void fingerprintUniqueness() {
        String fp1 = cacheService.computeFingerprint("user-1", "{\"score\":80}", "CAREER_EXPLANATION", "v1", "gemini-3.8-flash");
        String fp2 = cacheService.computeFingerprint("user-1", "{\"score\":80}", "CAREER_EXPLANATION", "v1", "gemini-3.8-flash");
        String fp3 = cacheService.computeFingerprint("user-1", "{\"score\":85}", "CAREER_EXPLANATION", "v1", "gemini-3.8-flash");
        String fp4 = cacheService.computeFingerprint("user-1", "{\"score\":80}", "CAREER_EXPLANATION", "v1", "gemini-3.5-flash");
        String fp5 = cacheService.computeFingerprint("user-1", "{\"score\":80}", "CAREER_EXPLANATION", "v1", "GEMINI", "shared-model");
        String fp6 = cacheService.computeFingerprint("user-1", "{\"score\":80}", "CAREER_EXPLANATION", "v1", "OPENROUTER", "shared-model");

        assertThat(fp1).isEqualTo(fp2);
        assertThat(fp1).isNotEqualTo(fp3);
        assertThat(fp1).isNotEqualTo(fp4);
        assertThat(fp5).isNotEqualTo(fp6);
    }

    @Test
    @DisplayName("Cache put and get retrieves exact response")
    void cachePutAndGet() {
        AiStructuredResponse resp = AiStructuredResponse.builder()
                .title("Cached Title")
                .summary("Cached summary")
                .source("gemini")
                .build();

        String key = "test-cache-key-1";
        cacheService.put(key, resp);

        AiStructuredResponse cached = cacheService.get(key);
        assertThat(cached).isNotNull();
        assertThat(cached.getTitle()).isEqualTo("Cached Title");
        assertThat(cached.getSummary()).isEqualTo("Cached summary");
    }

    @Test
    @DisplayName("Cache clear empties the in-memory cache")
    void cacheClear() {
        cacheService.put("k1", AiStructuredResponse.builder().title("T1").build());
        cacheService.put("k2", AiStructuredResponse.builder().title("T2").build());
        assertThat(cacheService.size()).isEqualTo(2);

        cacheService.clear();
        assertThat(cacheService.size()).isEqualTo(0);
        assertThat(cacheService.get("k1")).isNull();
    }
}
