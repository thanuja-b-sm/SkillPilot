package com.skillpilot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.response.CareerMatchResponse;
import com.skillpilot.entity.*;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.*;
import com.skillpilot.service.matching.CareerMatchingEngineV5;
import com.skillpilot.service.matching.CareerMatchingProfile;
import com.skillpilot.service.matching.UserCareerEvidence;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CareerDiscoveryService {

    private final UserRepository userRepository;
    private final CareerRepository careerRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserInterestDomainRepository userInterestDomainRepository;
    private final UserCareerInterestRepository userCareerInterestRepository;
    private final UserQuestionAnswerRepository userQuestionAnswerRepository;
    private final CareerMatchResultRepository careerMatchResultRepository;
    private final CareerOrientationProfileRepository careerOrientationProfileRepository;
    private final CareerEducationProfileRepository careerEducationProfileRepository;
    private final CareerTransferableRoleRepository careerTransferableRoleRepository;
    private final CareerEvidenceService careerEvidenceService;
    private final CareerMatchingEngineV5 careerMatchingEngineV5;
    private final RecommendationHistoryService recommendationHistoryService;
    private final CareerMapper careerMapper;
    private final ObjectMapper objectMapper;

    /**
     * Read model for current career recommendations.
     * If a valid CURRENT recommendation run matches the user's current inputs fingerprint,
     * it returns the cached immutable results directly without recalculation or DB mutations.
     * If evidence changed or no CURRENT run exists, it evaluates v5 and creates a new immutable run.
     */
    @Transactional
    public List<CareerMatchResponse> getOrCalculateCurrentMatches(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        UserCareerEvidence userEvidence = buildUserEvidence(user);
        String algoVer = recommendationHistoryService.getActiveAlgorithmVersion();
        String datasetVer = recommendationHistoryService.getActiveDatasetVersion();
        Map<String, Object> configMap = recommendationHistoryService.captureConfigMap();

        String currentFingerprint = recommendationHistoryService.computeInputFingerprint(userEvidence, algoVer, datasetVer, configMap);

        Optional<RecommendationRun> currentRunOpt = recommendationHistoryService.findCurrentRun(userId);
        if (currentRunOpt.isPresent()) {
            RecommendationRun currentRun = currentRunOpt.get();
            if (Objects.equals(currentRun.getInputFingerprint(), currentFingerprint)) {
                log.debug("Current recommendation run {} is up-to-date for user {} (fingerprint: {})",
                        currentRun.getId(), userId, currentFingerprint);
                return recommendationHistoryService.mapRunResultsToResponses(currentRun);
            }
        }

        String trigger = currentRunOpt.isEmpty()
                ? RecommendationHistoryService.TRIGGER_INITIAL_EVALUATION
                : RecommendationHistoryService.TRIGGER_EVIDENCE_UPDATED;

        return calculateAndRecordRun(user, userEvidence, trigger);
    }

    /**
     * Backward-compatible alias for reading matches.
     */
    @Transactional
    public List<CareerMatchResponse> getUserCareerMatches(String userId) {
        return getOrCalculateCurrentMatches(userId);
    }

    /**
     * Explicit recalculation triggered by the user or system event.
     * Always forces a new recommendation run with TRIGGER_MANUAL_RECALCULATION.
     */
    @Transactional
    public List<CareerMatchResponse> recalculateMatches(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        UserCareerEvidence userEvidence = buildUserEvidence(user);
        return calculateAndRecordRun(user, userEvidence, RecommendationHistoryService.TRIGGER_MANUAL_RECALCULATION);
    }

    /**
     * Direct calculate and persist method maintained for full backward compatibility.
     */
    @Transactional
    public List<CareerMatchResponse> calculateAndPersistCareerMatches(String userId) {
        return recalculateMatches(userId);
    }

    @Transactional
    protected List<CareerMatchResponse> calculateAndRecordRun(User user, UserCareerEvidence userEvidence, String trigger) {
        List<Career> activeCareers = careerRepository.findByIsActiveTrue();
        if (activeCareers.isEmpty()) {
            return Collections.emptyList();
        }

        List<CareerMatchingProfile> profiles = buildCareerProfiles(activeCareers);
        Map<String, Career> careerMap = activeCareers.stream()
                .collect(Collectors.toMap(Career::getId, c -> c));

        // Evaluate using authoritative CareerMatchingEngineV5
        List<CareerMatchingEngineV5.CareerFitResultV5> calculations = new ArrayList<>();
        for (CareerMatchingProfile profile : profiles) {
            CareerMatchingEngineV5.CareerFitResultV5 calc = careerMatchingEngineV5.matchCareer(profile, userEvidence);
            calculations.add(calc);
        }

        // Deterministic Ranking
        List<CareerMatchingEngineV5.CareerFitResultV5> rankedCalculations = careerMatchingEngineV5.rank(calculations);

        // Record immutable run and persist results
        RecommendationRun run = recommendationHistoryService.recordSuccessfulRun(
                user,
                userEvidence,
                profiles,
                rankedCalculations,
                careerMap,
                trigger
        );

        return recommendationHistoryService.mapRunResultsToResponses(run);
    }

    public UserCareerEvidence buildUserEvidence(User user) {
        String userId = user.getId();
        List<UserSkill> userSkills = userSkillRepository.findByUserId(userId);
        List<UserInterestDomain> interestDomains = userInterestDomainRepository.findByUserId(userId);
        List<UserCareerInterest> careerInterests = userCareerInterestRepository.findByUserId(userId);
        List<UserQuestionAnswer> answers = userQuestionAnswerRepository.findByUserId(userId);

        // Safe Skill evidence map (null level preserved for unassessed)
        Map<String, Integer> userSkillMap = new HashMap<>();
        for (UserSkill us : userSkills) {
            if (us.getSkill() != null && us.getSkill().getId() != null) {
                String sId = us.getSkill().getId();
                Integer lvl = us.getLevel();
                if (!userSkillMap.containsKey(sId) || (lvl != null && (userSkillMap.get(sId) == null || lvl > userSkillMap.get(sId)))) {
                    userSkillMap.put(sId, lvl);
                }
            }
        }

        Set<String> userInterestDomains = interestDomains.stream()
                .map(UserInterestDomain::getDomain)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<String, CareerPreference> preferenceMap = careerInterests.stream()
                .collect(Collectors.toMap(
                        uci -> uci.getCareer() != null ? uci.getCareer().getId() : "",
                        UserCareerInterest::getPreference,
                        (existing, replacement) -> replacement
                ));

        Map<String, Double> orientationScores = careerEvidenceService.computeOrientationScores(answers);

        return UserCareerEvidence.builder()
                .user(user)
                .userSkillMap(userSkillMap)
                .interestDomains(userInterestDomains)
                .careerPreferences(preferenceMap)
                .orientationScores(orientationScores)
                .build();
    }

    public List<CareerMatchingProfile> buildCareerProfiles(List<Career> activeCareers) {
        List<String> careerIds = activeCareers.stream().map(Career::getId).collect(Collectors.toList());
        Map<String, List<CareerOrientationProfile>> orientationMap = careerOrientationProfileRepository
                .findByCareerIdIn(careerIds).stream()
                .collect(Collectors.groupingBy(cop -> cop.getCareer() != null ? cop.getCareer().getId() : ""));

        Map<String, List<CareerEducationProfile>> educationMap = careerEducationProfileRepository
                .findByCareerIdIn(careerIds).stream()
                .collect(Collectors.groupingBy(cep -> cep.getCareer() != null ? cep.getCareer().getId() : ""));

        Map<String, List<CareerTransferableRole>> transferableRoleMap = careerTransferableRoleRepository
                .findByCareerIdIn(careerIds).stream()
                .collect(Collectors.groupingBy(ctr -> ctr.getCareer() != null ? ctr.getCareer().getId() : ""));

        List<CareerMatchingProfile> profiles = new ArrayList<>();
        for (Career career : activeCareers) {
            profiles.add(CareerMatchingProfile.builder()
                    .career(career)
                    .orientationProfiles(orientationMap.getOrDefault(career.getId(), Collections.emptyList()))
                    .educationProfiles(educationMap.getOrDefault(career.getId(), Collections.emptyList()))
                    .transferableRoles(transferableRoleMap.getOrDefault(career.getId(), Collections.emptyList()))
                    .build());
        }
        return profiles;
    }
}
