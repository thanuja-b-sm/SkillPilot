package com.skillpilot.dto.request;

import jakarta.validation.constraints.AssertTrue;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BackupRestoreVerificationRequest {
    @AssertTrue(message = "Explicit confirmation is required to restore a backup into an isolated verification database.")
    private boolean confirmIsolatedRestore;
}
