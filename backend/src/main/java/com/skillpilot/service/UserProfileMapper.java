package com.skillpilot.service;

import com.skillpilot.dto.response.UserProfileResponse;
import com.skillpilot.dto.response.UserSkillResponse;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserSkill;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class UserProfileMapper {

    private final CompletionCalculatorService completionCalculatorService;

    public UserProfileMapper(CompletionCalculatorService completionCalculatorService) {
        this.completionCalculatorService = completionCalculatorService;
    }

    public UserProfileResponse toProfileResponse(User user) {
        if (user == null) {
            return null;
        }

        List<UserSkillResponse> skillResponses = new ArrayList<>();
        if (user.getSkills() != null) {
            skillResponses = user.getSkills().stream()
                    .map(this::toSkillResponse)
                    .collect(Collectors.toList());
        }

        int completion = completionCalculatorService.calculateCompletionPercentage(user);
        String roleValue = (user.getRole() != null) ? user.getRole().getValue() : "STUDENT";

        return UserProfileResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .title(user.getTitle())
                .education(user.getEducation())
                .institutionName(user.getInstitutionName())
                .degreeLevel(user.getDegreeLevel())
                .majorFieldOfStudy(user.getMajorFieldOfStudy())
                .graduationYear(user.getGraduationYear())
                .educationStatus(user.getEducationStatus())
                .experienceYears(user.getExperienceYears())
                .employmentStatus(user.getEmploymentStatus())
                .currentJobTitle(user.getCurrentJobTitle())
                .currentIndustry(user.getCurrentIndustry())
                .relevantExperienceYears(user.getRelevantExperienceYears())
                .location(user.getLocation())
                .country(user.getCountry())
                .preferredWorkMode(user.getPreferredWorkMode())
                .preferredEmploymentType(user.getPreferredEmploymentType())
                .careerGoal(user.getCareerGoal())
                .weeklyHoursAvailable(user.getWeeklyHoursAvailable())
                .preferredLearningPace(user.getPreferredLearningPace())
                .preferredRoadmapDuration(user.getPreferredRoadmapDuration())
                .careerInterests(user.getCareerInterests())
                .completionPercentage(completion)
                .userRole(roleValue)
                .role(roleValue)
                .skills(skillResponses)
                .build();
    }

    public UserSkillResponse toSkillResponse(UserSkill userSkill) {
        if (userSkill == null) {
            return null;
        }

        return UserSkillResponse.builder()
                .skillId(userSkill.getSkill() != null ? userSkill.getSkill().getId() : null)
                .name(userSkill.getSkill() != null ? userSkill.getSkill().getName() : null)
                .category(userSkill.getSkill() != null ? userSkill.getSkill().getCategory() : null)
                .level(userSkill.getLevel())
                .source(userSkill.getSource() != null ? userSkill.getSource().name() : null)
                .confidence(userSkill.getConfidence() != null ? userSkill.getConfidence().name() : null)
                .verifiedAt(userSkill.getVerifiedAt())
                .updatedAt(userSkill.getUpdatedAt())
                .build();
    }
}
