package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.OkbCareerPublication;
import com.skillpilot.entity.okb.OkbEnums;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OkbCareerPublicationRepository extends JpaRepository<OkbCareerPublication, String> {
    List<OkbCareerPublication> findByCareerIdOrderByRevisionNumberDesc(String careerId);

    Optional<OkbCareerPublication> findByCareerIdAndPublicationStatusAndIsCurrentPublishedTrue(
            String careerId, OkbEnums.PublicationStatus status);
}
