package com.skillpilot.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CareerEducationResponse {
    private String id;
    private String careerId;
    private String careerTitle;
    private String fieldOfStudy;
    private String relevanceTier;
    private Double relevanceScore;
    private String degreeLevel;
    private LocalDateTime createdAt;
}
