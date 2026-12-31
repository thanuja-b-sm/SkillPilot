package com.skillpilot.service.demo;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

/**
 * Opt-in CLI runner for seeding the 10 synthetic demo students into the local dev database.
 * NEVER runs unless {@code --skillpilot.demo.seed=true} (or {@code SKILLPILOT_DEMO_SEED=true}) is explicitly supplied.
 */
@Component
@ConditionalOnProperty(name = "skillpilot.demo.seed", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class DemoStudentSeederRunner implements ApplicationRunner {

    private final DemoStudentSeederService seederService;

    @Override
    public void run(ApplicationArguments args) {
        Path credPath = Path.of("..", "local-data", "demo-student-credentials.txt");
        log.info("Starting opt-in idempotent SkillPilot demo student seeder...");
        var results = seederService.seedAll(credPath);
        long created = results.stream().filter(DemoStudentSeederService.SeededStudentReport::created).count();
        log.info("Demo student seeding complete: {} newly created, {} already existed (skipped).",
                created, results.size() - created);
    }
}
