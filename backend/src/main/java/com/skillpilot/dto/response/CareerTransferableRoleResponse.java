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
public class CareerTransferableRoleResponse {
    private String id;
    private String careerId;
    private String careerTitle;
    private String sourceRole;
    private BigDecimal transferCoefficient;
    private String rationale;
    private LocalDateTime createdAt;
}
