package com.skillpilot.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Configurable planning defaults for the deterministic Roadmap Engine (v6.0).
 * Keeps capacity buffer policy centralized and validated without altering Phase 4 scoring.
 */
@Component
@ConfigurationProperties(prefix = "skillpilot.roadmap")
@Getter
@Setter
public class RoadmapProperties {

    public static final BigDecimal DEFAULT_CAPACITY_BUFFER_RATIO = new BigDecimal("0.85");
    public static final BigDecimal MIN_CAPACITY_BUFFER_RATIO = new BigDecimal("0.50");
    public static final BigDecimal MAX_CAPACITY_BUFFER_RATIO = new BigDecimal("1.00");

    private BigDecimal capacityBufferRatio = DEFAULT_CAPACITY_BUFFER_RATIO;

    public BigDecimal resolveValidatedBufferRatio(BigDecimal requested) {
        BigDecimal value = requested != null ? requested
                : (capacityBufferRatio != null ? capacityBufferRatio : DEFAULT_CAPACITY_BUFFER_RATIO);
        if (value.compareTo(MIN_CAPACITY_BUFFER_RATIO) < 0 || value.compareTo(MAX_CAPACITY_BUFFER_RATIO) > 0) {
            throw new IllegalArgumentException(
                    "Capacity buffer ratio must be between 0.50 and 1.00 (got " + value + ").");
        }
        return value;
    }
}
