package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbDatasetRelease;
import com.skillpilot.entity.okb.OkbEnums;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OkbDatasetReleaseRepository extends JpaRepository<OkbDatasetRelease, String> {
    Optional<OkbDatasetRelease> findByProviderAndVersionAndSha256Checksum(
            String provider, String version, String sha256Checksum);

    List<OkbDatasetRelease> findByProviderAndImportStatus(
            String provider, OkbEnums.ReleaseImportStatus importStatus);
}
