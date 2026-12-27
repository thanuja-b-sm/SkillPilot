package com.skillpilot.service.market;

import com.skillpilot.dto.response.DatasetImportPreviewResponse;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class BlsMarketAdapterTest {

    private final BlsMarketAdapter adapter = new BlsMarketAdapter();

    @Test
    void parsesValidOewsAndProjectionRowsForUs() {
        String csv = """
                career_id,soc_code,metric_type,value,unit,currency,geography,period_start,period_end,sample_size,methodology
                software-engineer,15-1252,MEDIAN_SALARY,130160,CURRENCY_ANNUAL,USD,US,2024-05-01,2024-05-31,1656880,BLS_OEWS_SURVEY
                software-engineer,15-1252,PROJECTED_GROWTH,17.9,PERCENT,,US,2023-01-01,2033-12-31,,BLS_10YR_EMPLOYMENT_PROJECTIONS
                """;

        BlsMarketAdapter.ParseResult result = adapter.parseReleaseStream(
                new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), "OEWS-2024", false);
        DatasetImportPreviewResponse preview = result.preview();

        assertTrue(preview.isValid());
        assertEquals("BLS", preview.getProvider());
        assertEquals("OFFICIAL_RELEASE", preview.getDataClassification());
        assertEquals(2, result.records().size());
        assertFalse(result.records().get(0).getIsProjection());
        assertTrue(result.records().get(1).getIsProjection());
        assertEquals("USD", result.records().get(0).getCurrency());
        assertEquals("US", result.records().get(0).getGeography());
    }

    @Test
    void rejectsNonUsGeographyAndInvalidSocCodes() {
        String csv = """
                career_id,soc_code,metric_type,value,currency,geography
                software-engineer,15-1252,MEDIAN_SALARY,100000,USD,LK
                software-engineer,BAD-SOC,EMPLOYMENT_COUNT,50000,,US
                """;

        BlsMarketAdapter.ParseResult result = adapter.parseReleaseStream(
                new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), "OEWS-2024", false);

        assertFalse(result.preview().isValid());
        assertEquals(0, result.records().size());
        assertEquals(2, result.preview().getErrors().size());
        assertTrue(result.preview().getErrors().stream().anyMatch(e -> "geography".equals(e.getField())));
        assertTrue(result.preview().getErrors().stream().anyMatch(e -> "soc_code".equals(e.getField())));
    }

    @Test
    void marksFixturesExplicitlyAndDeduplicatesIdenticalRows() {
        String csv = """
                career_id,soc_code,metric_type,value,geography,period_start,period_end
                data-scientist,15-2051,EMPLOYMENT_COUNT,192710,US,2024-05-01,2024-05-31
                data-scientist,15-2051,EMPLOYMENT_COUNT,192710,US,2024-05-01,2024-05-31
                """;

        BlsMarketAdapter.ParseResult result = adapter.parseReleaseStream(
                new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), "FIXTURE-1", true);

        assertTrue(result.preview().isValid());
        assertEquals("DEVELOPMENT_FIXTURE", result.preview().getDataClassification());
        assertEquals(1, result.records().size());
        assertEquals(1, result.preview().getDuplicateCount());
        assertEquals("INSUFFICIENT_DATA", result.records().get(0).getConfidence());
    }
}
