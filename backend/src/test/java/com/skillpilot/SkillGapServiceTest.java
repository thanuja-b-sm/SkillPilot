package com.skillpilot;

import com.skillpilot.dto.response.SkillGapAnalysisResponse;
import com.skillpilot.entity.*;
import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.repository.UserTargetCareerRepository;
import com.skillpilot.service.CareerMapper;
import com.skillpilot.service.SkillGapAnalysisEngine;
import com.skillpilot.service.SkillGapService;
import com.skillpilot.service.assessment.Phase3StudentProfileQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SkillGapServiceTest {

    @Mock
    private UserTargetCareerRepository userTargetCareerRepository;
    @Mock
    private CareerRepository careerRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private Phase3StudentProfileQueryService phase3QueryService;

    private SkillGapService skillGapService;

    @BeforeEach
    void setUp() {
        SkillGapAnalysisEngine engine = new SkillGapAnalysisEngine(new CareerMapper());
        skillGapService = new SkillGapService(
                userTargetCareerRepository,
                careerRepository,
                userRepository,
                engine,
                phase3QueryService
        );
    }

    private Phase3StudentProfileQueryService.Phase3StudentEvidenceSnapshot snapshotWithPython(String userId) {
        var evidence = new Phase3StudentProfileQueryService.EvidenceItemSnapshot(
                "ev-1",
                "py",
                "Python",
                4,
                AssessmentEnums.SkillEvidenceSource.PROJECT,
                AssessmentEnums.VerificationStatus.UNVERIFIED,
                LocalDate.of(2026, 12, 1)
        );
        return new Phase3StudentProfileQueryService.Phase3StudentEvidenceSnapshot(
                userId,
                new Phase3StudentProfileQueryService.AcademicSnapshot("Bachelor's", "Computer Science", 3, 2027),
                null,
                List.of(evidence)
        );
    }

    @Test
    void targetCareerIsAuthoritative() {
        String userId = "user-123";

        Skill python = Skill.builder().id("py").name("Python").build();
        Career targetCareer = Career.builder()
                .id("ai-solutions-engineer")
                .title("AI Solutions Engineer")
                .category("AI & Machine Learning")
                .isActive(true)
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(python).requiredLevel(4).isEssential(true).build()
                ))
                .build();

        UserTargetCareer utc = UserTargetCareer.builder()
                .id("utc-1")
                .user(User.builder().id(userId).build())
                .career(targetCareer)
                .build();

        when(userTargetCareerRepository.findByUserId(userId)).thenReturn(Optional.of(utc));
        when(phase3QueryService.getEvidenceSnapshot(userId)).thenReturn(snapshotWithPython(userId));

        SkillGapAnalysisResponse response = skillGapService.getSkillGapForTargetCareer(userId);

        assertThat(response).isNotNull();
        assertThat(response.getCareer().getId()).isEqualTo("ai-solutions-engineer");
        assertThat(response.getCareer().getTitle()).isEqualTo("AI Solutions Engineer");
        assertThat(response.getReadinessScore()).isEqualTo(100);
    }

    @Test
    void changingTargetChangesAnalysis() {
        String userId = "user-123";

        Skill python = Skill.builder().id("py").name("Python").build();
        Skill figma = Skill.builder().id("figma").name("Figma").build();

        Career career1 = Career.builder()
                .id("data-scientist")
                .title("Data Scientist")
                .isActive(true)
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(python).requiredLevel(4).isEssential(true).build()
                ))
                .build();

        Career career2 = Career.builder()
                .id("ui-ux-designer")
                .title("UI/UX Designer")
                .isActive(true)
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r2").skill(figma).requiredLevel(4).isEssential(true).build()
                ))
                .build();

        User user = User.builder().id(userId).build();
        when(phase3QueryService.getEvidenceSnapshot(userId)).thenReturn(snapshotWithPython(userId));

        UserTargetCareer utc1 = UserTargetCareer.builder().id("utc-1").user(user).career(career1).build();
        when(userTargetCareerRepository.findByUserId(userId)).thenReturn(Optional.of(utc1));
        SkillGapAnalysisResponse res1 = skillGapService.getSkillGapForTargetCareer(userId);
        assertThat(res1.getCareer().getId()).isEqualTo("data-scientist");
        assertThat(res1.getReadinessScore()).isEqualTo(100);

        UserTargetCareer utc2 = UserTargetCareer.builder().id("utc-2").user(user).career(career2).build();
        when(userTargetCareerRepository.findByUserId(userId)).thenReturn(Optional.of(utc2));
        SkillGapAnalysisResponse res2 = skillGapService.getSkillGapForTargetCareer(userId);
        assertThat(res2.getCareer().getId()).isEqualTo("ui-ux-designer");
        assertThat(res2.getReadinessScore()).isEqualTo(0);
        assertThat(res2.getRequirements().get(0).getStatus()).isEqualTo("UNASSESSED");
    }
}
