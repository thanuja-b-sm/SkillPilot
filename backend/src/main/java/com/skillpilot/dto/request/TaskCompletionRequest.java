package com.skillpilot.dto.request;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaskCompletionRequest {
    private Boolean completed;
    private String note;
}
