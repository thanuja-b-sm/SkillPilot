package com.skillpilot.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoadmapPreferencesRequest {

    @Min(value = 3, message = "Duration must be at least 3 months")
    @Max(value = 12, message = "Duration cannot exceed 12 months")
    private Integer durationMonths;

    @Min(value = 2, message = "Weekly hours must be at least 2")
    @Max(value = 60, message = "Weekly hours cannot exceed 60")
    private Integer weeklyHours;
}
