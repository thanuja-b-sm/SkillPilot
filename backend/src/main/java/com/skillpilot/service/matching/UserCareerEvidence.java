package com.skillpilot.service.matching;

import com.skillpilot.entity.CareerPreference;
import com.skillpilot.entity.User;
import lombok.Builder;
import lombok.Getter;

import java.util.Collections;
import java.util.Map;
import java.util.Set;

@Getter
@Builder
public class UserCareerEvidence {
    private final User user;
    @Builder.Default
    private final Map<String, Integer> userSkillMap = Collections.emptyMap();
    @Builder.Default
    private final Set<String> interestDomains = Collections.emptySet();
    @Builder.Default
    private final Map<String, CareerPreference> careerPreferences = Collections.emptyMap();
    @Builder.Default
    private final Map<String, Double> orientationScores = Collections.emptyMap();
}
