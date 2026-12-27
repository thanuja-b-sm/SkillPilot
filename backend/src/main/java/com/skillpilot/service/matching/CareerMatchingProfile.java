package com.skillpilot.service.matching;

import com.skillpilot.entity.Career;
import com.skillpilot.entity.CareerEducationProfile;
import com.skillpilot.entity.CareerOrientationProfile;
import com.skillpilot.entity.CareerTransferableRole;
import lombok.Builder;
import lombok.Getter;

import java.util.Collections;
import java.util.List;

@Getter
@Builder
public class CareerMatchingProfile {
    private final Career career;
    @Builder.Default
    private final List<CareerOrientationProfile> orientationProfiles = Collections.emptyList();
    @Builder.Default
    private final List<CareerEducationProfile> educationProfiles = Collections.emptyList();
    @Builder.Default
    private final List<CareerTransferableRole> transferableRoles = Collections.emptyList();
}
