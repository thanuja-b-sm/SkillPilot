package com.skillpilot.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminAiProviderOrderRequest {

    @NotEmpty(message = "Provider order must not be empty")
    private List<String> providerOrder;
}
