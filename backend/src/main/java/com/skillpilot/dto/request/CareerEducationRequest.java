package com.skillpilot.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CareerEducationRequest {

    @NotBlank(message = "Field of study is required")
    private String fieldOfStudy;

    @NotBlank(message = "Relevance tier is required")
    private String relevanceTier; // PRIMARY, TRANSFERABLE, ADJACENT, UNRELATED

    private Double relevanceScore;
    private String degreeLevel;
}
