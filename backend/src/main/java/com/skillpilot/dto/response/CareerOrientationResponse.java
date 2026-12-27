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
public class CareerOrientationResponse {
    private String id;
    private String careerId;
    private String careerTitle;
    private String dimension;
    private int expectedLevel;
    private int importanceWeight;
    private LocalDateTime createdAt;
}
