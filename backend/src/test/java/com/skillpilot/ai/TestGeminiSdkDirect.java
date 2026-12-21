package com.skillpilot.ai;

import com.google.genai.Client;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class TestGeminiSdkDirect {

    @Test
    void runDirectSdkCall() throws Exception {
        String runLive = System.getenv("RUN_LIVE_AI_TEST");
        String apiKey = System.getenv("GEMINI_API_KEY");
        Assumptions.assumeTrue(
                "true".equalsIgnoreCase(runLive) && apiKey != null && !apiKey.isBlank(),
                "Skipping live Gemini SDK test unless RUN_LIVE_AI_TEST=true and GEMINI_API_KEY is set."
        );

        Client client = Client.builder()
                .apiKey(apiKey)
                .build();

        GenerateContentConfig config = GenerateContentConfig.builder()
                .temperature(0.1f)
                .maxOutputTokens(100)
                .build();

        GenerateContentResponse response = client.models.generateContent(
                "gemini-3.8-flash",
                "Reply with exactly: GEMINI_LIVE_OK",
                config
        );

        assertThat(response).isNotNull();
        assertThat(response.text()).isNotBlank();
    }
}
