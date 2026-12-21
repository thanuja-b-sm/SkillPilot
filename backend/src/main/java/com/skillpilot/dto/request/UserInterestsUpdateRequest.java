package com.skillpilot.dto.request;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserInterestsUpdateRequest {
    private List<String> domains;
    private List<CareerInterestSelectionRequest> careerInterests;
}
