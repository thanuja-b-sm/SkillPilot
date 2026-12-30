package com.skillpilot.service;

import com.skillpilot.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class CompletionCalculatorService {

    /**
     * Computes student profile completeness strictly from profile fields (out of 100%).
     * Deliberately excludes skill evidence coverage so the two concepts remain distinct.
     */
    public int calculateCompletionPercentage(User user) {
        if (user == null) {
            return 0;
        }

        int score = 0;

        // 1. Identity Context (25%)
        if (StringUtils.hasText(user.getName())) score += 7;
        if (StringUtils.hasText(user.getTitle())) score += 6;
        if (StringUtils.hasText(user.getLocation())) score += 6;
        if (StringUtils.hasText(user.getCountry())) score += 6;

        // 2. Education Foundation (25%)
        if (StringUtils.hasText(user.getEducation()) || StringUtils.hasText(user.getDegreeLevel())) score += 9;
        if (StringUtils.hasText(user.getInstitutionName())) score += 8;
        if (StringUtils.hasText(user.getMajorFieldOfStudy())) score += 8;

        // 3. Experience Background (25%)
        if (StringUtils.hasText(user.getEmploymentStatus())) score += 9;
        if (StringUtils.hasText(user.getCurrentJobTitle()) || StringUtils.hasText(user.getCurrentIndustry())) score += 8;
        if ((user.getExperienceYears() != null && user.getExperienceYears() > 0)
                || (user.getRelevantExperienceYears() != null && user.getRelevantExperienceYears() > 0)) score += 8;

        // 4. Career Goal & Preferences (25%)
        if (StringUtils.hasText(user.getCareerInterests())) score += 10;
        if (StringUtils.hasText(user.getCareerGoal())) score += 8;
        if (StringUtils.hasText(user.getPreferredWorkMode()) || StringUtils.hasText(user.getPreferredEmploymentType())) score += 7;

        return Math.min(100, Math.max(0, score));
    }
}
