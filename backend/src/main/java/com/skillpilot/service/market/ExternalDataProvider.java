package com.skillpilot.service.market;

import com.skillpilot.dto.response.DatasetImportPreviewResponse;

import java.io.InputStream;
import java.util.List;

/**
 * Contract for active external data providers in SkillPilot.
 * Only O*NET (taxonomy) and Sri Lanka DCS (local labour-market context) are active.
 */
public interface ExternalDataProvider {

    String sourceCode();

    String displayName();

    String acquisitionMode();

    boolean isConfigured();

    List<String> supportedGeographies();

    DatasetImportPreviewResponse validateAndPreview(InputStream input, String sourceVersion, boolean developmentFixture);
}
