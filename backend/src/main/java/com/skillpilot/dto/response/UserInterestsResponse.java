package com.skillpilot.dto.response;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserInterestsResponse {
    private List<String> domains;
    private List<UserCareerInterestItemResponse> careerInterests;
}
