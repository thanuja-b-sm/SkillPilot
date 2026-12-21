package com.skillpilot.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSkillResponse {
    private String skillId;
    private String name;
    private String category;
    private Integer level;
    private String source;
    private String confidence;
    private java.time.LocalDateTime verifiedAt;
    private java.time.LocalDateTime updatedAt;
}
