package com.skillpilot.dto.request;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiExplainMarketRequest {
    private String careerId;
    private String geography; // US, LK, GLOBAL
}
