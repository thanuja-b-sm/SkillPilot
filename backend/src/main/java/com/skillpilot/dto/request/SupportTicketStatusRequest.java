package com.skillpilot.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTicketStatusRequest {

    @NotBlank(message = "Status cannot be empty")
    private String status; // OPEN, IN_PROGRESS, WAITING_FOR_USER, RESOLVED, CLOSED
}
