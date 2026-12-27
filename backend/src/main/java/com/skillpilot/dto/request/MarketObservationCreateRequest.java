package com.skillpilot.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketObservationCreateRequest {

    @NotBlank(message = "Career ID is required")
    private String careerId;

    @NotBlank(message = "Source is required")
    private String source;

    @NotBlank(message = "Metric type is required")
    private String metricType;

    private Double numericValue;
    private String textValue;
    private String unit;
    private String currency;

    @Builder.Default
    private String geography = "GLOBAL";

    private LocalDate periodStart;
    private LocalDate periodEnd;
    private Long sampleSize;
    private String coverage;
    private String methodology;

    @Builder.Default
    private String confidence = "HIGH";

    @Builder.Default
    private Boolean isProjection = false;
}
