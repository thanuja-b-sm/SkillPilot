package com.skillpilot.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaskMoveRequest {
    @NotNull(message = "New planned week is required")
    @Min(value = 1, message = "Planned week must be at least 1")
    private Integer newPlannedWeek;
}
