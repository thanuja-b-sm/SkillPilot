package com.skillpilot.service.okb;

import lombok.Builder;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

@Data
@Builder
public class OkbImportReport {
    private String provider;
    private String releaseVersion;
    private String releaseId;
    private String releaseChecksum;
    private boolean dryRun;
    private boolean alreadyImported;
    private String status; // COMPLETED | DRY_RUN_OK | ALREADY_IMPORTED | FAILED
    private String validationStatus;
    private long elapsedMs;

    @Builder.Default
    private Map<String, Long> inserted = new LinkedHashMap<>();
    @Builder.Default
    private Map<String, Long> alreadyExisting = new LinkedHashMap<>();
    @Builder.Default
    private Map<String, Long> rejected = new LinkedHashMap<>();
    @Builder.Default
    private Map<String, Long> unresolved = new LinkedHashMap<>();
    @Builder.Default
    private Map<String, Long> dbCounts = new LinkedHashMap<>();

    private boolean checksumsVerified;
    private boolean countsReconciled;
    private boolean referentialIntegrityOk;
    private String errorMessage;
}
