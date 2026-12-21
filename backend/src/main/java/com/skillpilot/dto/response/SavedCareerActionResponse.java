package com.skillpilot.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SavedCareerActionResponse {
    private String message;
    private String careerId;
    private boolean saved;
}
