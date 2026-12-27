package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketObservationResponse {

    private String id;
    private String careerId;
    private String careerTitle;
    private String source;
    private String sourceExternalId;
    private String sourceVersion;
    private String metricType;
    private Double numericValue;
    private String textValue;
    private String unit;
    private String currency;
    private String geography;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private Long sampleSize;
    private String coverage;
    private String methodology;
    private String confidence;
    private Boolean isProjection;
    private String dataClassification;
    private Boolean isSyntheticFixture;
    private LocalDateTime retrievedAt;
}
