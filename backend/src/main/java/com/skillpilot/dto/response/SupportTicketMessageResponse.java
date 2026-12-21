package com.skillpilot.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTicketMessageResponse {
    private String id;
    private String ticketId;
    private String senderId;
    private String senderRole;
    private String message;
    private Boolean isInternalNote;
    private LocalDateTime createdAt;
}
