package com.skillpilot.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CareerOrientationRequest {

    @NotBlank(message = "Orientation dimension is required")
    private String dimension; // ANALYTICAL, SYSTEMS, CREATIVE, PEOPLE, STRUCTURED_EXECUTION, EXPLORATORY, LEADERSHIP_OWNERSHIP

    @NotNull(message = "Expected level is required")
    @Min(value = 1, message = "Expected level must be >= 1")
    @Max(value = 5, message = "Expected level must be <= 5")
    private Integer expectedLevel;

    private Integer importanceWeight;
}
