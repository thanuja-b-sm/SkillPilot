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
public class SupportTicketResponse {
    private String id;
    private String ticketNumber;
    private String userId;
    private String userName;
    private String userEmail;
    private String category;
    private String subject;
    private String description;
    private String priority;
    private String status;
    private String assignedAdminId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
