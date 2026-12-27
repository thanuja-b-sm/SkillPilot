package com.skillpilot.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerExternalMappingRequest {

    @NotBlank(message = "Career ID is required")
    private String careerId;

    @NotBlank(message = "Source is required (active: ONET, DCS)")
    private String source;

    @NotBlank(message = "External ID is required")
    private String externalId;

    private String sourceVersion;

    @Builder.Default
    private String mappingConfidence = "HIGH";
}
