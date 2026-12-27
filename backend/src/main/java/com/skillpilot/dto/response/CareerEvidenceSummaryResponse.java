package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerEvidenceSummaryResponse {
    private String userId;
    private String userName;
    private LocalDateTime lastEvaluatedAt;

    private TargetCareerEvidenceDto targetCareer;

    @Builder.Default
    private List<CareerIntentEvidenceDto> careerIntent = new ArrayList<>();

    @Builder.Default
    private List<InterestEvidenceDto> interests = new ArrayList<>();

    @Builder.Default
    private List<SkillEvidenceDto> skills = new ArrayList<>();

    private EducationEvidenceDto education;

    private ExperienceEvidenceDto experience;

    @Builder.Default
    private List<WorkOrientationSignalDto> workOrientation = new ArrayList<>();

    private WorkPreferencesEvidenceDto workPreferences;

    private EvidenceCoverageDto coverage;
}
