package com.skillpilot.repository.guidance;

import com.skillpilot.entity.guidance.CareerWorkValueProfile;
import com.skillpilot.entity.guidance.GuidanceEnums;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CareerWorkValueProfileRepository extends JpaRepository<CareerWorkValueProfile, String> {
    List<CareerWorkValueProfile> findByCareerIdOrderByValueCodeAsc(String careerId);
    List<CareerWorkValueProfile> findByCareerIdAndReviewStatusOrderByValueCodeAsc(
            String careerId, GuidanceEnums.WorkValueReviewStatus status);
}
