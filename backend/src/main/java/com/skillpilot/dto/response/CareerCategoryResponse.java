package com.skillpilot.dto.response;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CareerCategoryResponse {
    private String name;
    private int careerCount;
    private List<String> exampleRoles;
    private List<String> careerTitles;
}
