package com.skillpilot.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SavedCareerStatusResponse {
    private String careerId;
    private boolean saved;
}
