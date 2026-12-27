package com.skillpilot.dto.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiStructuredResponse {
    private String title;
    private String summary;
    private List<String> keyPoints;
    private String nextStep;
    private List<String> limitations;
    private List<String> groundedFacts;
    private String promptVersion;
    private String model;
    private String source;
    private String correlationId;
    private boolean cached;
    private Long latencyMs;
    private String providerStatus;
}
