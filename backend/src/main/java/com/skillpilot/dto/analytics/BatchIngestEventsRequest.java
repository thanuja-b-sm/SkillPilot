package com.skillpilot.dto.analytics;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BatchIngestEventsRequest {
    private List<ProductEventDto> events;
}
