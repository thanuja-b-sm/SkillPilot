package com.skillpilot.dto.analytics;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiProductAnalyticsResponse {
    private String window;
    private long totalRequests;
    private long liveGeminiResponses;
    private long fallbackResponses;
    private Double fallbackRate; // e.g. 100.0% when Gemini is blocked
    private Map<String, Long> requestsByUseCase;
    private String note;
}
