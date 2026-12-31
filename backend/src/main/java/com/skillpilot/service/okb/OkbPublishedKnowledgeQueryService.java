package com.skillpilot.service.okb;

import com.skillpilot.entity.okb.*;
import com.skillpilot.repository.okb.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Read-only contract exposing ONLY currently PUBLISHED OKB career snapshots,
 * their approved mappings, and approved curated RIASEC profiles.
 * Never exposes DRAFT, PENDING_REVIEW, WITHDRAWN, or SUPERSEDED records.
 */
@Service
@RequiredArgsConstructor
public class OkbPublishedKnowledgeQueryService {

    private final OkbCareerPublicationRepository publicationRepo;
    private final OkbOccupationMappingRepository occMapRepo;

    public record PublishedCareerSnapshot(
            OkbCareerPublication publication,
            CareerRiasecProfile riasecProfile,
            List<OkbOccupationMapping> approvedMappings
    ) {}

    @Transactional(readOnly = true)
    public Optional<PublishedCareerSnapshot> findCurrentPublished(String careerId) {
        return publicationRepo
                .findByCareerIdAndPublicationStatusAndIsCurrentPublishedTrue(
                        careerId, OkbEnums.PublicationStatus.PUBLISHED)
                .map(pub -> new PublishedCareerSnapshot(
                        pub,
                        pub.getRiasecProfile(),
                        occMapRepo.findByCareerIdAndIsCurrentTrue(careerId).stream()
                                .filter(m -> m.getReviewStatus() == OkbEnums.ReviewStatus.APPROVED)
                                .toList()
                ));
    }
}
