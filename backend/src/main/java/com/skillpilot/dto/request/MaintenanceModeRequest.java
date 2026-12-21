package com.skillpilot.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MaintenanceModeRequest {

    @JsonProperty("isMaintenanceMode")
    @JsonAlias({"isMaintenanceMode", "maintenanceMode", "enabled"})
    @NotNull(message = "Maintenance mode state is required")
    private Boolean isMaintenanceMode;

    private String message;
}
