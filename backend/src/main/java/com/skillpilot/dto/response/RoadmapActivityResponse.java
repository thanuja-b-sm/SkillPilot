package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoadmapActivityResponse {
    private String id;
    private String activityType;
    private String taskId;
    private String metadata;
    private LocalDateTime createdAt;
}
