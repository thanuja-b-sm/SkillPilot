package com.skillpilot.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MatchingConfigPublishRequest {

    @NotNull(message = "Skill weight is required")
    @DecimalMin(value = "0.0", message = "Skill weight must be >= 0")
    @DecimalMax(value = "1.0", message = "Skill weight must be <= 1")
    private BigDecimal skillWeight;

    @NotNull(message = "Interest weight is required")
    @DecimalMin(value = "0.0", message = "Interest weight must be >= 0")
    @DecimalMax(value = "1.0", message = "Interest weight must be <= 1")
    private BigDecimal interestWeight;

    @NotNull(message = "Orientation weight is required")
    @DecimalMin(value = "0.0", message = "Orientation weight must be >= 0")
    @DecimalMax(value = "1.0", message = "Orientation weight must be <= 1")
    private BigDecimal orientationWeight;

    @NotNull(message = "Experience weight is required")
    @DecimalMin(value = "0.0", message = "Experience weight must be >= 0")
    @DecimalMax(value = "1.0", message = "Experience weight must be <= 1")
    private BigDecimal experienceWeight;

    @NotNull(message = "Education weight is required")
    @DecimalMin(value = "0.0", message = "Education weight must be >= 0")
    @DecimalMax(value = "1.0", message = "Education weight must be <= 1")
    private BigDecimal educationWeight;

    @NotNull(message = "Strong fit threshold is required")
    @Min(value = 0, message = "Strong fit threshold must be >= 0")
    @Max(value = 100, message = "Strong fit threshold must be <= 100")
    private Integer thresholdStrongFit;

    @NotNull(message = "Good fit threshold is required")
    @Min(value = 0, message = "Good fit threshold must be >= 0")
    @Max(value = 100, message = "Good fit threshold must be <= 100")
    private Integer thresholdGoodFit;

    @NotNull(message = "Possible fit threshold is required")
    @Min(value = 0, message = "Possible fit threshold must be >= 0")
    @Max(value = 100, message = "Possible fit threshold must be <= 100")
    private Integer thresholdPossibleFit;

    private Integer minEvidenceThreshold;
}
