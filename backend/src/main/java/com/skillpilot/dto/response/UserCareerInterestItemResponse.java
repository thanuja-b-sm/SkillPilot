package com.skillpilot.dto.response;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserCareerInterestItemResponse {
    private String careerId;
    private String careerTitle;
    private String category;
    private String preference; // "INTERESTED", "MAYBE", "DISMISSED"
}
