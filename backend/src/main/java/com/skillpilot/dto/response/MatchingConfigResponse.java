package com.skillpilot.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MatchingConfigResponse {
    private String id;
    private String version;
    private String algorithmVersion;
    private BigDecimal skillWeight;
    private BigDecimal interestWeight;
    private BigDecimal orientationWeight;
    private BigDecimal experienceWeight;
    private BigDecimal educationWeight;
    private Integer thresholdStrongFit;
    private Integer thresholdGoodFit;
    private Integer thresholdPossibleFit;
    private Integer minEvidenceThreshold;
    private String status;
    private LocalDateTime publishedAt;
    private LocalDateTime createdAt;
}
