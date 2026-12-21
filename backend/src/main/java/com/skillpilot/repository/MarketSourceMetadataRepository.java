package com.skillpilot.repository;

import com.skillpilot.entity.MarketSourceMetadata;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MarketSourceMetadataRepository extends JpaRepository<MarketSourceMetadata, String> {
    Optional<MarketSourceMetadata> findBySource(String source);
}
