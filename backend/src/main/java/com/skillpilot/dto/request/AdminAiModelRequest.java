package com.skillpilot.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminAiModelRequest {
    @NotBlank(message = "Model name cannot be blank")
    private String model;
}
