package com.skillpilot.repository.okb;

import com.skillpilot.entity.okb.CareerRiasecProfile;
import com.skillpilot.entity.okb.OkbEnums;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CareerRiasecProfileRepository extends JpaRepository<CareerRiasecProfile, String> {
    List<CareerRiasecProfile> findByCareerIdOrderByRevisionNumberDesc(String careerId);

    Optional<CareerRiasecProfile> findByCareerIdAndIsCurrentTrueAndReviewStatus(
            String careerId, OkbEnums.ReviewStatus reviewStatus);
}
