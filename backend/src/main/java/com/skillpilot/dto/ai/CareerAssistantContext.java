package com.skillpilot.dto.ai;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class CareerAssistantContext {
    private final String targetCareerTitle;
    private final List<String> topCareerMatches;
    private final String currentFocusTask;
    private final List<String> prominentSkillGaps;
    private final String userQuestion;
    private final List<ChatMessage> conversationHistory;

    @Getter
    @Builder
    public static class ChatMessage {
        private final String role; // "user" or "assistant"
        private final String message;
    }
}
