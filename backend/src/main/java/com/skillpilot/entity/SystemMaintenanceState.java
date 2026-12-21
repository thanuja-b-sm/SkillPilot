package com.skillpilot.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "system_maintenance_state")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemMaintenanceState {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "is_maintenance_mode", nullable = false)
    @Builder.Default
    private Boolean isMaintenanceMode = false;

    @Column(name = "maintenance_message", length = 500)
    private String maintenanceMessage;

    @Column(name = "updated_by", length = 150)
    private String updatedBy;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public boolean isMaintenanceMode() {
        return Boolean.TRUE.equals(isMaintenanceMode);
    }

    public void setMaintenanceMode(boolean maintenanceMode) {
        this.isMaintenanceMode = maintenanceMode;
    }
}
