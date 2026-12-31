package com.skillpilot.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminAiIdleShutdownRequest {

    private boolean enabled;

    @Min(value = 0, message = "Hours must be between 0 and 24")
    @Max(value = 24, message = "Hours must be between 0 and 24")
    private int hours;

    @Min(value = 0, message = "Minutes must be between 0 and 59")
    @Max(value = 59, message = "Minutes must be between 0 and 59")
    private int minutes;
}
