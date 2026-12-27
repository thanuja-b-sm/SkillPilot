package com.skillpilot.dto.request;

import com.skillpilot.dto.ai.CareerAssistantContext;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiAssistantChatRequest {
    @NotBlank(message = "Question is required")
    private String question;
    private List<CareerAssistantContext.ChatMessage> history;
}
