package com.skillpilot.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StagedReviewActionRequest {

    @NotBlank(message = "Review action is required (APPROVE, REJECT, MERGE, DEFER)")
    private String action;

    private String notes;
    private String editedTitle;
    private String editedCategory;
    private String editedDescription;
}
