package com.skillpilot.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CareerInterestSelectionRequest {
    @NotBlank(message = "Career ID is required")
    private String careerId;

    @NotBlank(message = "Preference is required")
    private String preference; // "INTERESTED", "MAYBE", "DISMISSED"
}
