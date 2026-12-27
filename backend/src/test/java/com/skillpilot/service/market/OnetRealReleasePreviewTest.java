package com.skillpilot.service.market;

import com.skillpilot.dto.response.DatasetImportPreviewResponse;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class OnetRealReleasePreviewTest {

    @Test
    void validatesRealOnet311ImportReadyCsvWhenPresent() throws Exception {
        Path csv = Path.of("..", "local-data", "05_import_ready", "onet", "onet_31_1_occupations.csv");
        Assumptions.assumeTrue(Files.exists(csv), "Skipping: local-data/05_import_ready/onet/onet_31_1_occupations.csv not present");

        OnetIngestionAdapter adapter = new OnetIngestionAdapter();
        try (InputStream in = Files.newInputStream(csv)) {
            DatasetImportPreviewResponse preview = adapter.validateAndPreview(in, "31.1", false);
            assertTrue(preview.isValid(), () -> "Expected valid O*NET 31.1 preview, errors=" + preview.getErrors());
            assertEquals("ONET", preview.getProvider());
            assertEquals("OFFICIAL_RELEASE", preview.getDataClassification());
            assertEquals(12, preview.getValidRows());
            assertEquals(0, preview.getRejectedCount());
            assertEquals(0, preview.getDuplicateCount());
        }
    }
}
