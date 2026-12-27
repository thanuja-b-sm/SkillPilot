package com.skillpilot.service.market;

import com.skillpilot.dto.response.DatasetImportPreviewResponse;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class BlsRealReleasePreviewTest {

    @Test
    void validatesRealBlsOewsAndProjectionsCsvsWhenPresent() throws Exception {
        Path oews = Path.of("..", "local-data", "05_import_ready", "bls", "bls_oews_may_2025.csv");
        Path proj = Path.of("..", "local-data", "05_import_ready", "bls", "bls_projections_2025_2035.csv");
        Assumptions.assumeTrue(Files.exists(oews) && Files.exists(proj), "Skipping: local-data BLS CSVs not present");

        BlsMarketAdapter adapter = new BlsMarketAdapter();

        try (InputStream in = Files.newInputStream(oews)) {
            DatasetImportPreviewResponse preview = adapter.validateAndPreview(in, "OEWS-2025-MAY", false);
            assertTrue(preview.isValid(), () -> "OEWS errors=" + preview.getErrors());
            assertEquals("BLS", preview.getProvider());
            assertEquals("OFFICIAL_RELEASE", preview.getDataClassification());
            assertEquals(64, preview.getValidRows());
            assertEquals(0, preview.getRejectedCount());
            assertEquals(0, preview.getDuplicateCount());
        }

        try (InputStream in = Files.newInputStream(proj)) {
            DatasetImportPreviewResponse preview = adapter.validateAndPreview(in, "EP-2025-2035", false);
            assertTrue(preview.isValid(), () -> "Projections errors=" + preview.getErrors());
            assertEquals("BLS", preview.getProvider());
            assertEquals("OFFICIAL_RELEASE", preview.getDataClassification());
            assertEquals(32, preview.getValidRows());
            assertEquals(0, preview.getRejectedCount());
            assertEquals(0, preview.getDuplicateCount());
        }
    }
}
