package com.skillpilot.dto.request;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PublishStagedCareersRequest {

    private String versionName;

    private String description;

    private String notes;
}
