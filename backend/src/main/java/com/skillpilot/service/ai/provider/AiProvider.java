package com.skillpilot.service.ai.provider;

import java.util.Locale;

public interface AiProvider {

    AiProviderResponse generate(AiPrompt prompt);

    AiHealthReport checkHealth();

    String getProviderName();

    default String getProviderId() {
        String name = getProviderName();
        return (name == null || name.isBlank()) ? "UNKNOWN" : name.trim().toUpperCase(Locale.ROOT);
    }

    String getModel();

    boolean isEnabled();

    void setEnabled(boolean enabled);

    void setModel(String model);
}
