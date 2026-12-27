package com.skillpilot.dto.request;

import lombok.*;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RelevantSkillsRequest {
    private List<String> careerIds;
    private Map<String, String> careerPreferences;
    private Map<String, Double> careerWeights;
}
