package com.skillpilot.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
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
public class CareerTransferableRoleRequest {

    @NotBlank(message = "Source role is required")
    private String sourceRole;

    @NotNull(message = "Transfer coefficient is required")
    @DecimalMin(value = "0.0", message = "Transfer coefficient must be >= 0.0")
    @DecimalMax(value = "1.0", message = "Transfer coefficient must be <= 1.0")
    private BigDecimal transferCoefficient;

    private String rationale;
}
