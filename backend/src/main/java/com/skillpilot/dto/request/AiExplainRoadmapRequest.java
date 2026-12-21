package com.skillpilot.dto.request;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiExplainRoadmapRequest {
    private String careerTitle;
    private String overallTimeline;
    private Integer overallReadiness;
    private List<String> phaseTitles;
}
