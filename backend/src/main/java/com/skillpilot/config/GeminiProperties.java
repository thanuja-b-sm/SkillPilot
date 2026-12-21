package com.skillpilot.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "gemini")
@Getter
@Setter
public class GeminiProperties {

    private String apiKey;
    private String model = "gemini-3.8-flash";
    private boolean enabled = true;
    private int timeoutMs = 15000;
    private double temperature = 0.1;
    private int maxOutputTokens = 1500;
    private int cacheTtlMinutes = 60;
    private String projectId = "skillpilot-v3-gemini";

    public boolean isConfigured() {
        return enabled && apiKey != null && !apiKey.isBlank();
    }

    public String getMaskedApiKey() {
        if (apiKey == null || apiKey.isBlank()) {
            return "NOT_CONFIGURED";
        }
        if (apiKey.length() > 8) {
            return apiKey.substring(0, 4) + "..." + apiKey.substring(apiKey.length() - 4);
        }
        return "CONFIGURED";
    }
}
