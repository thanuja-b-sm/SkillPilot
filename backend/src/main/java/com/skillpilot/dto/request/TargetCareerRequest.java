package com.skillpilot.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TargetCareerRequest {

    @NotBlank(message = "Career ID is required")
    private String careerId;

    @Size(max = 32, message = "Selection source must not exceed 32 characters")
    private String selectionSource;

    @Size(max = 64, message = "Source evaluation ID must not exceed 64 characters")
    private String sourceEvaluationId;
}
