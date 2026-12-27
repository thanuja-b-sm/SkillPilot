package com.skillpilot.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserResourceTrackRequest {

    private String taskId;

    @NotNull(message = "interactionType is required (OPENED, SAVED)")
    private String interactionType;

    private String feedback; // HELPFUL, NOT_HELPFUL
}
