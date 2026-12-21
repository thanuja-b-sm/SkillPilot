package com.skillpilot.dto.request;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiResourceGuidanceRequest {
    private String taskId;
    private String skillId;
}
