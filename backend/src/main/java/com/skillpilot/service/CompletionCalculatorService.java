package com.skillpilot.service;

import com.skillpilot.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class CompletionCalculatorService {

    public int calculateCompletionPercentage(User user) {
        if (user == null) {
            return 0;
        }

        int score = 0;

        // 1. Identity Context (20%)
        if (StringUtils.hasText(user.getName())) score += 5;
        if (StringUtils.hasText(user.getTitle())) score += 5;
        if (StringUtils.hasText(user.getLocation())) score += 5;
        if (StringUtils.hasText(user.getCountry())) score += 5;

        // 2. Education Foundation (20%)
        if (StringUtils.hasText(user.getEducation()) || StringUtils.hasText(user.getDegreeLevel())) score += 7;
        if (StringUtils.hasText(user.getInstitutionName())) score += 7;
        if (StringUtils.hasText(user.getMajorFieldOfStudy())) score += 6;

        // 3. Experience Background (20%)
        if (StringUtils.hasText(user.getEmploymentStatus())) score += 7;
        if (StringUtils.hasText(user.getCurrentJobTitle()) || StringUtils.hasText(user.getCurrentIndustry())) score += 7;
        if ((user.getExperienceYears() != null && user.getExperienceYears() > 0)
                || (user.getRelevantExperienceYears() != null && user.getRelevantExperienceYears() > 0)) score += 6;

        // 4. Career Interests & Direction (20%)
        if (StringUtils.hasText(user.getCareerInterests())) score += 8;
        if (StringUtils.hasText(user.getCareerGoal())) score += 6;
        if (StringUtils.hasText(user.getPreferredWorkMode()) || StringUtils.hasText(user.getPreferredEmploymentType())) score += 6;

        // 5. Skills Assessed (20%)
        int ratedSkills = user.getSkills() != null ? user.getSkills().size() : 0;
        score += Math.min(20, ratedSkills * 4);

        return Math.min(100, Math.max(0, score));
    }
}
