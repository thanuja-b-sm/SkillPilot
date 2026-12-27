package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterestEvidenceDto {
    private String domain;
    private String source;     // USER_PROVIDED
    private String confidence; // HIGH
    private LocalDateTime updatedAt;
}
