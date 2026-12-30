package com.skillpilot.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoadmapGenerateRequest {

    @Min(value = 3, message = "Duration must be at least 3 months")
    @Max(value = 12, message = "Duration cannot exceed 12 months")
    private Integer durationMonths;

    @Min(value = 2, message = "Weekly hours must be at least 2")
    @Max(value = 60, message = "Weekly hours cannot exceed 60")
    private Integer weeklyHours;

    @DecimalMin(value = "0.50", message = "Capacity buffer ratio must be at least 0.50")
    @DecimalMax(value = "1.00", message = "Capacity buffer ratio cannot exceed 1.00")
    private BigDecimal capacityBufferRatio;
}
