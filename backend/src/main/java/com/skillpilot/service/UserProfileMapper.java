package com.skillpilot.service;

import com.skillpilot.dto.response.UserProfileResponse;
import com.skillpilot.entity.User;
import org.springframework.stereotype.Component;

import java.util.List;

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
                .skills(List.of())
                .build();
    }
}
