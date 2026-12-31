package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbDatasetRelease;
import com.skillpilot.entity.okb.OkbEnums;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OkbDatasetReleaseRepository extends JpaRepository<OkbDatasetRelease, String> {
    Optional<OkbDatasetRelease> findByProviderAndVersionAndSha256Checksum(
            String provider, String version, String sha256Checksum);

    List<OkbDatasetRelease> findByProviderAndImportStatus(
            String provider, OkbEnums.ReleaseImportStatus importStatus);

    @Query("""
            SELECT r FROM OkbDatasetRelease r
            WHERE (:provider IS NULL OR UPPER(r.provider) = UPPER(:provider))
              AND (:importStatus IS NULL OR r.importStatus = :importStatus)
            """)
    Page<OkbDatasetRelease> findFiltered(
            @Param("provider") String provider,
            @Param("importStatus") OkbEnums.ReleaseImportStatus importStatus,
            Pageable pageable);
}
