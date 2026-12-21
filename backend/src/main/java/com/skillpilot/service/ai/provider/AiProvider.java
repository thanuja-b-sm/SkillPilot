package com.skillpilot.service.ai.provider;

public interface AiProvider {

    AiProviderResponse generate(AiPrompt prompt);

    AiHealthReport checkHealth();

    String getProviderName();

    String getModel();

    boolean isEnabled();

    void setEnabled(boolean enabled);

    void setModel(String model);
}
