package com.skillpilot.service.market;

import com.skillpilot.dto.response.DatasetImportPreviewResponse;

import java.io.InputStream;
import java.util.List;

/**
 * Contract for active external data providers in SkillPilot.
 * Phase 1 active providers: O*NET (occupation/skills taxonomy) and BLS (US reference market data).
 * DCS is deferred from the initial ten-career demonstration; ESCO, Adzuna, and ILOSTAT remain retired.
 */
public interface ExternalDataProvider {

    String sourceCode();

    String displayName();

    String acquisitionMode();

    boolean isConfigured();

    List<String> supportedGeographies();

    DatasetImportPreviewResponse validateAndPreview(InputStream input, String sourceVersion, boolean developmentFixture);
}
