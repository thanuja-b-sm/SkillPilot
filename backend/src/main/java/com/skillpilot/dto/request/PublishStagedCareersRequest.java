package com.skillpilot.dto.request;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PublishStagedCareersRequest {

    private String versionName;

    private String description;

    private String notes;

    /**
     * Optional explicit subset of approved staged_career_records IDs to publish.
     * When null or empty, all APPROVED staged records are published (existing behavior).
     */
    private List<String> recordIds;
}
