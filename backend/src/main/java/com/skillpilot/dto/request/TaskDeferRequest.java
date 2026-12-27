package com.skillpilot.dto.request;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaskDeferRequest {
    private String reason;
    private Integer deferWeeks;
}
