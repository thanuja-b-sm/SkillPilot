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
public class SupportTicketMessageRequest {

    @NotBlank(message = "Message text cannot be empty")
    private String message;

    private Boolean isInternalNote;
}
