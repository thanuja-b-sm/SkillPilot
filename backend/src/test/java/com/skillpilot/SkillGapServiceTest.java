package com.skillpilot;

import com.skillpilot.dto.response.SkillGapAnalysisResponse;
import com.skillpilot.entity.*;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.repository.UserSkillRepository;
import com.skillpilot.repository.UserTargetCareerRepository;
import com.skillpilot.service.CareerMapper;
import com.skillpilot.service.SkillGapAnalysisEngine;
import com.skillpilot.service.SkillGapService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
    private UserSkillRepository userSkillRepository;
    @Mock
    private UserRepository userRepository;

    private SkillGapService skillGapService;

    @BeforeEach
    void setUp() {
        SkillGapAnalysisEngine engine = new SkillGapAnalysisEngine(new CareerMapper());
        skillGapService = new SkillGapService(
                userTargetCareerRepository,
                careerRepository,
                userSkillRepository,
                userRepository,
                engine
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
        when(userSkillRepository.findByUserId(userId)).thenReturn(List.of(
                UserSkill.builder().id("us-1").skill(python).level(4).build()
        ));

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
        // User has Python level 4, but Figma unassessed
        when(userSkillRepository.findByUserId(userId)).thenReturn(List.of(
                UserSkill.builder().id("us-1").skill(python).level(4).build()
        ));

        // When target is Data Scientist
        UserTargetCareer utc1 = UserTargetCareer.builder().id("utc-1").user(user).career(career1).build();
        when(userTargetCareerRepository.findByUserId(userId)).thenReturn(Optional.of(utc1));
        SkillGapAnalysisResponse res1 = skillGapService.getSkillGapForTargetCareer(userId);
        assertThat(res1.getCareer().getId()).isEqualTo("data-scientist");
        assertThat(res1.getReadinessScore()).isEqualTo(100);

        // When target changes to UI/UX Designer
        UserTargetCareer utc2 = UserTargetCareer.builder().id("utc-2").user(user).career(career2).build();
        when(userTargetCareerRepository.findByUserId(userId)).thenReturn(Optional.of(utc2));
        SkillGapAnalysisResponse res2 = skillGapService.getSkillGapForTargetCareer(userId);
        assertThat(res2.getCareer().getId()).isEqualTo("ui-ux-designer");
        assertThat(res2.getReadinessScore()).isEqualTo(0);
        assertThat(res2.getRequirements().get(0).getStatus()).isEqualTo("UNASSESSED");
    }
}
