package com.skillpilot.service;

import com.skillpilot.dto.request.ProfileUpdateRequest;
import com.skillpilot.dto.response.UserProfileResponse;
import com.skillpilot.entity.User;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserProfileService {

    private final UserRepository userRepository;
    private final UserProfileMapper userProfileMapper;
    private final CompletionCalculatorService completionCalculatorService;

    public UserProfileService(
            UserRepository userRepository,
            UserProfileMapper userProfileMapper,
            CompletionCalculatorService completionCalculatorService) {
        this.userRepository = userRepository;
        this.userProfileMapper = userProfileMapper;
        this.completionCalculatorService = completionCalculatorService;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getUserProfile(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User profile not found with ID: " + userId));
        return userProfileMapper.toProfileResponse(user);
    }

    @Transactional
    public UserProfileResponse updateUserProfile(String userId, ProfileUpdateRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User profile not found with ID: " + userId));

        if (request != null) {
            if (request.getName() != null && !request.getName().isBlank()) {
                user.setName(request.getName().trim());
            }
            user.setTitle(trimToNull(request.getTitle()));
            user.setEducation(trimToNull(request.getEducation()));
            user.setInstitutionName(trimToNull(request.getInstitutionName()));
            user.setDegreeLevel(trimToNull(request.getDegreeLevel()));
            user.setMajorFieldOfStudy(trimToNull(request.getMajorFieldOfStudy()));
            user.setGraduationYear(request.getGraduationYear());
            user.setEducationStatus(trimToNull(request.getEducationStatus()));
            if (user.getDegreeLevel() != null || user.getMajorFieldOfStudy() != null || user.getInstitutionName() != null) {
                user.setEducationSource(com.skillpilot.entity.EvidenceSource.USER_PROVIDED);
                user.setEducationConfidence(com.skillpilot.entity.EvidenceConfidence.MEDIUM);
            }

            user.setExperienceYears(request.getExperienceYears() != null ? request.getExperienceYears() : 0);
            user.setEmploymentStatus(trimToNull(request.getEmploymentStatus()));
            user.setCurrentJobTitle(trimToNull(request.getCurrentJobTitle()));
            user.setCurrentIndustry(trimToNull(request.getCurrentIndustry()));
            user.setRelevantExperienceYears(request.getRelevantExperienceYears());
            if (user.getCurrentJobTitle() != null || user.getCurrentIndustry() != null || (user.getExperienceYears() != null && user.getExperienceYears() > 0)) {
                user.setExperienceSource(com.skillpilot.entity.EvidenceSource.USER_PROVIDED);
                user.setExperienceConfidence(com.skillpilot.entity.EvidenceConfidence.MEDIUM);
            }

            user.setLocation(trimToNull(request.getLocation()));
            user.setCountry(trimToNull(request.getCountry()));

            user.setPreferredWorkMode(trimToNull(request.getPreferredWorkMode()));
            user.setPreferredEmploymentType(trimToNull(request.getPreferredEmploymentType()));
            user.setCareerGoal(trimToNull(request.getCareerGoal()));
            user.setCareerInterests(trimToNull(request.getCareerInterests()));
            if (user.getPreferredWorkMode() != null || user.getPreferredEmploymentType() != null || user.getCareerGoal() != null) {
                user.setWorkPreferencesSource(com.skillpilot.entity.EvidenceSource.USER_PROVIDED);
                user.setWorkPreferencesConfidence(com.skillpilot.entity.EvidenceConfidence.HIGH);
            }
        }
        user.setCompletionPercentage(completionCalculatorService.calculateCompletionPercentage(user));
        User savedUser = userRepository.save(user);

        return userProfileMapper.toProfileResponse(savedUser);
    }
    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

}
