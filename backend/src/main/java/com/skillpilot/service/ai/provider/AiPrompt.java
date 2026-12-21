package com.skillpilot.service.ai.provider;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AiPrompt {
    private final String systemInstruction;
    private final String userPrompt;
    private final String promptVersion;
    private final String contextType;
}
