package com.skillpilot.service.market;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

@Component
@RequiredArgsConstructor
@Slf4j
public class MarketSourceScheduler {

    private final MarketSourceHealthService healthService;
    private final AtomicBoolean isRunning = new AtomicBoolean(false);

    /**
     * Periodic scheduled check (every 6 hours).
     * Uses atomic concurrency guard to ensure duplicate executions cannot overlap.
     */
    @Scheduled(fixedDelay = 21600000, initialDelay = 60000)
    public void runScheduledSourceHealthCheck() {
        if (!isRunning.compareAndSet(false, true)) {
            log.info("MarketSourceScheduler check already in progress. Skipping duplicate execution.");
            return;
        }

        try {
            log.info("MarketSourceScheduler: Verifying metadata status for active providers (ONET, BLS)...");
            // Non-intrusive health check for active sources only; retired providers are never called.
            healthService.getActiveSourceHealth().forEach(h -> {
                log.debug("Active source [{}] status: {}", h.getSource(), h.getStatus());
            });
        } catch (Exception e) {
            log.error("MarketSourceScheduler encountered error: {}", e.getMessage(), e);
        } finally {
            isRunning.set(false);
        }
    }
}
