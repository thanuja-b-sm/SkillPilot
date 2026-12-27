package com.skillpilot.dto.request;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BulkApproveRequest {

    private String ingestionRunId;

    @Builder.Default
    private Boolean onlyHighConfidence = true;
}
