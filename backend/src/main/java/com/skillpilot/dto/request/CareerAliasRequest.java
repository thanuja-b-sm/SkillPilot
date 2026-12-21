package com.skillpilot.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerAliasRequest {

    @NotBlank(message = "Career ID is required")
    private String careerId;

    @NotBlank(message = "Alias title is required")
    private String aliasTitle;

    @Builder.Default
    private String source = "MANUAL";
}
