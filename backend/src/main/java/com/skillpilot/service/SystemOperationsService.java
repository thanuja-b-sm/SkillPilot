package com.skillpilot.service;

import com.skillpilot.entity.CareerDatasetVersion;
import com.skillpilot.entity.SystemMaintenanceState;
import com.skillpilot.entity.User;
import com.skillpilot.entity.guidance.Phase4ScoringConfiguration;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.repository.*;
import com.skillpilot.repository.guidance.Phase4ScoringConfigurationRepository;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.ThreadMXBean;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class SystemOperationsService {

    private final SystemMaintenanceStateRepository maintenanceStateRepository;
    private final Phase4ScoringConfigurationRepository phase4ScoringConfigRepository;
    private final CareerDatasetVersionRepository datasetVersionRepository;
    private final CareerRepository careerRepository;
    private final SkillRepository skillRepository;
    private final QuestionRepository questionRepository;
    private final LearningResourceRepository learningResourceRepository;
    private final UserRepository userRepository;
    private final com.skillpilot.repository.guidance.Phase4GuidanceEvaluationRepository phase4EvaluationRepository;
    private final RoadmapRepository roadmapRepository;
    private final SupportTicketRepository supportTicketRepository;
    private final SystemErrorEventRepository errorEventRepository;
    private final AdminAuditService auditService;
    private final DataSource dataSource;

    private static final String SINGLETON_ID = "system-maintenance-singleton";

    @Getter
    @Builder
    public static class SystemHealthStatus {
        private final String apiStatus; // HEALTHY
        private final long uptimeSeconds;
        private final String uptimeFormatted;
        private final long jvmUsedMemoryMb;
        private final long jvmTotalMemoryMb;
        private final long jvmMaxMemoryMb;
        private final int activeThreadCount;
        private final String databaseStatus; // CONNECTED / DEGRADED
        private final long databaseLatencyMs;
        private final boolean isMaintenanceMode;
        private final String maintenanceMessage;
        private final String activeAlgorithmVersion;
        private final String activeConfigVersion;
        private final String activeDatasetVersion;
        private final Map<String, Long> masterDataCounts;
    }

    @Getter
    @Builder
    public static class SystemMetricsSummary {
        private final long totalUsers;
        private final long activeUsers;
        private final long disabledUsers;
        private final long totalCareers;
        private final long activeCareers;
        private final long totalSkills;
        private final long activeSkills;
        private final long totalQuestions;
        private final long activeQuestions;
        private final long totalResources;
        private final long activeResources;
        private final long totalRecommendationRuns;
        private final long totalRoadmaps;
        private final long openTickets;
        private final long unresolvedErrors;
    }

    @Transactional(readOnly = true)
    public SystemMaintenanceState getMaintenanceState() {
        return maintenanceStateRepository.findById(SINGLETON_ID)
                .orElseGet(() -> SystemMaintenanceState.builder()
                        .id(SINGLETON_ID)
                        .isMaintenanceMode(false)
                        .maintenanceMessage("System is operational.")
                        .updatedBy("system")
                        .updatedAt(LocalDateTime.now())
                        .build());
    }

    @Transactional
    public SystemMaintenanceState setMaintenanceMode(boolean enable, String message, User admin, String clientIp) {
        SystemMaintenanceState state = getMaintenanceState();
        boolean before = state.isMaintenanceMode();
        state.setMaintenanceMode(enable);
        if (message != null && !message.isBlank()) {
            state.setMaintenanceMessage(message.trim());
        }
        state.setUpdatedBy(admin != null ? admin.getEmail() : "system");
        state.setUpdatedAt(LocalDateTime.now());
        SystemMaintenanceState saved = maintenanceStateRepository.save(state);

        auditService.record(
                admin != null ? admin.getId() : "system",
                admin != null ? admin.getEmail() : "admin@skillpilot.io",
                "MAINTENANCE_MODE_TOGGLE",
                "SYSTEM_MAINTENANCE",
                SINGLETON_ID,
                "Maintenance: " + before,
                "Maintenance: " + enable + " (Message: " + state.getMaintenanceMessage() + ")",
                "SUCCESS",
                clientIp
        );

        log.info("System maintenance mode changed: {} by {}", enable, admin != null ? admin.getEmail() : "system");
        return saved;
    }

    public SystemHealthStatus getSystemHealth() {
        // 1. JVM stats
        long uptimeMs = ManagementFactory.getRuntimeMXBean().getUptime();
        long uptimeSec = uptimeMs / 1000;
        String uptimeFormatted = String.format("%dd %02dh %02dm %02ds",
                uptimeSec / 86400, (uptimeSec % 86400) / 3600, (uptimeSec % 3600) / 60, uptimeSec % 60);

        MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
        long usedMem = memoryBean.getHeapMemoryUsage().getUsed() / (1024 * 1024);
        long totalMem = memoryBean.getHeapMemoryUsage().getCommitted() / (1024 * 1024);
        long maxMem = memoryBean.getHeapMemoryUsage().getMax() / (1024 * 1024);

        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
        int threadCount = threadBean.getThreadCount();

        // 2. DB latency check
        String dbStatus = "CONNECTED";
        long dbLatencyMs = 0;
        long start = System.currentTimeMillis();
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT 1")) {
            if (rs.next()) {
                dbLatencyMs = System.currentTimeMillis() - start;
            }
        } catch (Exception e) {
            dbStatus = "DEGRADED: " + e.getMessage();
            dbLatencyMs = -1;
        }

        // 3. Versions
        Phase4ScoringConfiguration activeConfig = phase4ScoringConfigRepository.findFirstByIsActiveTrue().orElse(null);
        String activeAlgorithmVersion = activeConfig != null
                ? activeConfig.getSuitabilityVersion() + " / " + activeConfig.getReadinessVersion()
                : "Unavailable";
        String activeConfigVersion = activeConfig != null
                ? activeConfig.getConfigVersion()
                : "Unavailable";
        String activeDataset = datasetVersionRepository.findFirstByStatusOrderByPublishedAtDesc("ACTIVE")
                .map(CareerDatasetVersion::getVersion)
                .orElse("Unavailable");

        // 4. Counts
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("careers", careerRepository.countByIsActiveTrue());
        counts.put("skills", skillRepository.countByIsActiveTrue());
        counts.put("questions", questionRepository.countByIsActiveTrue());
        counts.put("resources", learningResourceRepository.count());

        SystemMaintenanceState maint = getMaintenanceState();

        return SystemHealthStatus.builder()
                .apiStatus("HEALTHY")
                .uptimeSeconds(uptimeSec)
                .uptimeFormatted(uptimeFormatted)
                .jvmUsedMemoryMb(usedMem)
                .jvmTotalMemoryMb(totalMem)
                .jvmMaxMemoryMb(maxMem)
                .activeThreadCount(threadCount)
                .databaseStatus(dbStatus)
                .databaseLatencyMs(dbLatencyMs)
                .isMaintenanceMode(maint.isMaintenanceMode())
                .maintenanceMessage(maint.getMaintenanceMessage())
                .activeAlgorithmVersion(activeAlgorithmVersion)
                .activeConfigVersion(activeConfigVersion)
                .activeDatasetVersion(activeDataset)
                .masterDataCounts(counts)
                .build();
    }

    public SystemMetricsSummary getMetricsSummary() {
        long totalUsers = userRepository.count();
        long activeUsers = userRepository.countByIsActiveTrue();
        long disabledUsers = totalUsers - activeUsers;

        return SystemMetricsSummary.builder()
                .totalUsers(totalUsers)
                .activeUsers(activeUsers)
                .disabledUsers(disabledUsers)
                .totalCareers(careerRepository.count())
                .activeCareers(careerRepository.countByIsActiveTrue())
                .totalSkills(skillRepository.count())
                .activeSkills(skillRepository.countByIsActiveTrue())
                .totalQuestions(questionRepository.count())
                .activeQuestions(questionRepository.countByIsActiveTrue())
                .totalResources(learningResourceRepository.count())
                .activeResources(learningResourceRepository.findAll().stream().filter(r -> "ACTIVE".equalsIgnoreCase(r.getStatus() != null ? r.getStatus().name() : "")).count())
                .totalRecommendationRuns(phase4EvaluationRepository.count())
                .totalRoadmaps(roadmapRepository.count())
                .openTickets(supportTicketRepository.countByStatus("OPEN"))
                .unresolvedErrors(errorEventRepository.countByIsResolvedFalse())
                .build();
    }

    public Map<String, Object> requestSystemRestart(User admin, String clientIp) {
        auditService.record(
                admin != null ? admin.getId() : "system",
                admin != null ? admin.getEmail() : "admin@skillpilot.io",
                "SYSTEM_RESTART_REQUEST",
                "SYSTEM",
                "runtime",
                "Status: RUNNING",
                "Status: RESTART_REQUESTED (Truthful response: Unsupported in standalone process)",
                "REJECTED",
                clientIp
        );

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("restartSupported", false);
        response.put("status", "UNAVAILABLE");
        response.put("message", "Restart mechanism unavailable in this deployment model. The application is running as an embedded Spring Boot Maven process. Please use your operating system service manager or container supervisor to trigger a process restart.");
        return response;
    }
}
