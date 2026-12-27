package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerIntentEvidenceDto {
    private String careerId;
    private String careerTitle;
    private String category;
    private String preference; // INTERESTED, MAYBE, NOT_FOR_ME
    private String source;     // USER_PROVIDED
    private String confidence; // HIGH
    private LocalDateTime updatedAt;
}
