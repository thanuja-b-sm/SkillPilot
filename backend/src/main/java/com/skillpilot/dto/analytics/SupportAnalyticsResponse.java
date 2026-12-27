package com.skillpilot.dto.analytics;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportAnalyticsResponse {
    private String window;
    private long ticketsCreated;
    private long ticketsResolved;
    private long ticketsReopened;
    private long openBacklog;
    private Map<String, Long> ticketsByCategory;
}
