package com.skillpilot.service;

import com.skillpilot.dto.request.RelevantSkillsRequest;
import com.skillpilot.dto.request.SkillRequest;
import com.skillpilot.dto.response.RelevantSkillResponse;
import com.skillpilot.dto.response.SkillCategoryResponse;
import com.skillpilot.dto.response.SkillImpactResponse;
import com.skillpilot.entity.*;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SkillService {

    private final SkillRepository skillRepository;
    private final SkillCategoryRepository categoryRepository;
    private final CareerSkillRequirementRepository requirementRepository;
    private final QuestionSkillMappingRepository mappingRepository;
    private final UserCareerInterestRepository userCareerInterestRepository;
    private final UserSkillRepository userSkillRepository;

    @Transactional(readOnly = true)
    public List<RelevantSkillResponse> getRelevantSkills(List<String> careerIds, String userId) {
        return getRelevantSkills(RelevantSkillsRequest.builder().careerIds(careerIds).build(), userId);
    }

    @Transactional(readOnly = true)
    public List<RelevantSkillResponse> getRelevantSkills(RelevantSkillsRequest request, String userId) {
        Map<String, Double> careerWeights = new HashMap<>();

        if (request != null && request.getCareerPreferences() != null && !request.getCareerPreferences().isEmpty()) {
            for (Map.Entry<String, String> entry : request.getCareerPreferences().entrySet()) {
                String cId = entry.getKey();
                String pref = entry.getValue();
                if ("INTERESTED".equalsIgnoreCase(pref)) {
                    careerWeights.put(cId, 1.0);
                } else if ("MAYBE".equalsIgnoreCase(pref)) {
                    careerWeights.put(cId, 0.5);
                } else {
                    // "NOT_FOR_ME" or other dismissed preferences excluded
                    careerWeights.put(cId, 0.0);
                }
            }
        } else if (request != null && request.getCareerWeights() != null && !request.getCareerWeights().isEmpty()) {
            careerWeights.putAll(request.getCareerWeights());
        } else if (request != null && request.getCareerIds() != null && !request.getCareerIds().isEmpty()) {
            for (String cId : request.getCareerIds()) {
                careerWeights.put(cId, 1.0);
            }
        } else if (userId != null && !userId.isBlank()) {
            List<UserCareerInterest> savedInterests = userCareerInterestRepository.findByUserId(userId);
            for (UserCareerInterest uci : savedInterests) {
                if (uci.getCareer() != null && Boolean.TRUE.equals(uci.getCareer().getIsActive())) {
                    if (uci.getPreference() == CareerPreference.INTERESTED) {
                        careerWeights.put(uci.getCareer().getId(), 1.0);
                    } else if (uci.getPreference() == CareerPreference.MAYBE) {
                        careerWeights.put(uci.getCareer().getId(), 0.5);
                    }
                }
            }
        }

        List<String> effectiveCareerIds = careerWeights.entrySet().stream()
                .filter(e -> e.getValue() > 0.0)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        if (effectiveCareerIds.isEmpty()) {
            return Collections.emptyList();
        }

        // Fetch requirements for the selected careers
        List<CareerSkillRequirement> requirements = new ArrayList<>();
        for (String cId : effectiveCareerIds) {
            requirements.addAll(requirementRepository.findByCareerId(cId));
        }
        if (requirements.isEmpty()) {
            return Collections.emptyList();
        }

        // Group requirements by skill
        Map<Skill, List<CareerSkillRequirement>> skillReqMap = requirements.stream()
                .filter(r -> r.getSkill() != null && Boolean.TRUE.equals(r.getSkill().getIsActive()))
                .collect(Collectors.groupingBy(CareerSkillRequirement::getSkill));

        if (skillReqMap.isEmpty()) {
            return Collections.emptyList();
        }

        // Fetch user's existing ratings if authenticated
        Map<String, Integer> userSkillLevels = new HashMap<>();
        if (userId != null && !userId.isBlank()) {
            List<UserSkill> userSkills = userSkillRepository.findByUserId(userId);
            for (UserSkill us : userSkills) {
                if (us.getSkill() != null) {
                    userSkillLevels.put(us.getSkill().getId(), us.getLevel());
                }
            }
        }

        List<RelevantSkillResponse> candidates = new ArrayList<>();

        for (Map.Entry<Skill, List<CareerSkillRequirement>> entry : skillReqMap.entrySet()) {
            Skill skill = entry.getKey();
            List<CareerSkillRequirement> reqs = entry.getValue();

            double totalWeight = reqs.stream()
                    .map(r -> r.getCareer().getId())
                    .distinct()
                    .mapToDouble(cId -> careerWeights.getOrDefault(cId, 0.0))
                    .sum();

            int appearanceCount = (int) reqs.stream()
                    .map(r -> r.getCareer().getId())
                    .distinct()
                    .count();

            boolean isEssential = reqs.stream().anyMatch(r -> Boolean.TRUE.equals(r.getIsEssential()));
            int recommendedLevel = reqs.stream()
                    .mapToInt(r -> r.getRequiredLevel() == null ? 1 : r.getRequiredLevel())
                    .max()
                    .orElse(1);

            List<String> careerTitles = reqs.stream()
                    .map(r -> r.getCareer().getTitle())
                    .distinct()
                    .collect(Collectors.toList());

            // Build authoritative explanation from master data
            String reason;
            if (appearanceCount > 1) {
                reason = "Relevant to " + appearanceCount + " of your selected career directions";
            } else if (isEssential) {
                reason = "Essential core requirement for " + careerTitles.get(0);
            } else {
                reason = "Key required skill for " + careerTitles.get(0);
            }

            int currentLevel = userSkillLevels.getOrDefault(skill.getId(), 0);

            candidates.add(RelevantSkillResponse.builder()
                    .skillId(skill.getId())
                    .name(skill.getName())
                    .categoryId(skill.getCategoryId())
                    .categoryName(skill.getCategoryName())
                    .category(skill.getCategoryName())
                    .reason(reason)
                    .appearanceCount(appearanceCount)
                    .weightScore(totalWeight)
                    .relevanceScore(totalWeight)
                    .isEssential(isEssential)
                    .recommendedLevel(recommendedLevel)
                    .currentLevel(currentLevel)
                    .careerTitles(careerTitles)
                    .build());
        }

        // Deterministic ranking:
        // 1. weightScore desc
        // 2. appearanceCount desc
        // 3. isEssential desc
        // 4. recommendedLevel desc
        // 5. name asc
        candidates.sort((a, b) -> {
            int compWeight = Double.compare(
                    b.getWeightScore() != null ? b.getWeightScore() : 0.0,
                    a.getWeightScore() != null ? a.getWeightScore() : 0.0
            );
            if (compWeight != 0) return compWeight;

            int compAppearance = Integer.compare(b.getAppearanceCount(), a.getAppearanceCount());
            if (compAppearance != 0) return compAppearance;

            int compEssential = Boolean.compare(b.isEssential(), a.isEssential());
            if (compEssential != 0) return compEssential;

            int compLevel = Integer.compare(b.getRecommendedLevel(), a.getRecommendedLevel());
            if (compLevel != 0) return compLevel;

            return a.getName().compareToIgnoreCase(b.getName());
        });

        // Clamp to focused range: 8 to 15 skills if available
        int targetSize = Math.min(candidates.size(), 15);
        return candidates.subList(0, targetSize);
    }

    @Transactional(readOnly = true)
    public List<SkillCategoryResponse> getActiveCategories() {
        List<Skill> activeSkills = skillRepository.findByIsActiveTrue();
        Map<String, Long> skillCounts = activeSkills.stream()
                .filter(s -> s.getCategoryId() != null)
                .collect(Collectors.groupingBy(Skill::getCategoryId, Collectors.counting()));

        return categoryRepository.findByIsActiveTrueOrderByDisplayOrderAsc().stream()
                .map(cat -> SkillCategoryResponse.builder()
                        .id(cat.getId())
                        .name(cat.getName())
                        .description(cat.getDescription())
                        .icon(cat.getIcon())
                        .displayOrder(cat.getDisplayOrder())
                        .isActive(cat.getIsActive())
                        .skillCount(skillCounts.getOrDefault(cat.getId(), 0L).intValue())
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<Skill> getActiveSkills() {
        return skillRepository.findByIsActiveTrue();
    }

    @Transactional(readOnly = true)
    public Skill getSkillById(String id) {
        return skillRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Skill", "id", id));
    }

    @Transactional(readOnly = true)
    public List<Skill> getAllSkillsAdmin(String search, Boolean active) {
        return skillRepository.findAll().stream()
                .filter(s -> active == null || active.equals(s.getIsActive()))
                .filter(s -> search == null || search.isBlank() ||
                        (s.getName() != null && s.getName().toLowerCase().contains(search.toLowerCase())) ||
                        (s.getCategory() != null && s.getCategory().toLowerCase().contains(search.toLowerCase())))
                .collect(Collectors.toList());
    }

    @Transactional
    public Skill activateSkill(String id) {
        Skill skill = skillRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Skill", "id", id));
        skill.setIsActive(true);
        return skillRepository.save(skill);
    }

    @Transactional
    public Skill createSkill(SkillRequest req) {
        String id = (req.getId() != null && !req.getId().isBlank()) ? req.getId() : UUID.randomUUID().toString();

        SkillCategory category = null;
        if (req.getCategoryId() != null && !req.getCategoryId().isBlank()) {
            category = categoryRepository.findById(req.getCategoryId()).orElse(null);
        }
        if (category == null && req.getCategory() != null && !req.getCategory().isBlank()) {
            category = categoryRepository.findByName(req.getCategory()).orElse(null);
        }
        if (category == null) {
            category = categoryRepository.findById("cat-prog-dev")
                    .orElseGet(() -> categoryRepository.findAll().stream().findFirst().orElse(null));
        }

        Skill skill = Skill.builder()
                .id(id)
                .name(req.getName())
                .skillCategory(category)
                .description(req.getDescription())
                .isActive(req.getIsActive() != null ? req.getIsActive() : true)
                .build();

        return skillRepository.save(skill);
    }

    @Transactional
    public Skill updateSkill(String id, SkillRequest req) {
        Skill skill = skillRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Skill", "id", id));

        skill.setName(req.getName());
        if (req.getCategoryId() != null && !req.getCategoryId().isBlank()) {
            categoryRepository.findById(req.getCategoryId()).ifPresent(skill::setCategory);
        } else if (req.getCategory() != null && !req.getCategory().isBlank()) {
            categoryRepository.findByName(req.getCategory()).ifPresent(skill::setCategory);
        }
        if (req.getDescription() != null) skill.setDescription(req.getDescription());
        if (req.getIsActive() != null) skill.setIsActive(req.getIsActive());

        return skillRepository.save(skill);
    }

    @Transactional
    public void deleteSkill(String id) {
        Skill skill = skillRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Skill", "id", id));

        // Soft deactivation
        skill.setIsActive(false);
        skillRepository.save(skill);
    }

    @Transactional(readOnly = true)
    public SkillImpactResponse getSkillImpact(String skillId) {
        Skill skill = skillRepository.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill", "id", skillId));

        List<CareerSkillRequirement> reqs = requirementRepository.findBySkillId(skillId);
        List<SkillImpactResponse.CareerSummary> affectedCareers = reqs.stream()
                .map(r -> SkillImpactResponse.CareerSummary.builder()
                        .id(r.getCareer().getId())
                        .title(r.getCareer().getTitle())
                        .isActive(Boolean.TRUE.equals(r.getCareer().getIsActive()))
                        .build())
                .distinct()
                .collect(Collectors.toList());

        long questionnaireMappingCount = mappingRepository.countBySkillId(skillId);

        return SkillImpactResponse.builder()
                .skillId(skill.getId())
                .name(skill.getName())
                .category(skill.getCategory())
                .isActive(Boolean.TRUE.equals(skill.getIsActive()))
                .careerCount(affectedCareers.size())
                .careerRequirementCount(reqs.size())
                .questionnaireMappingCount((int) questionnaireMappingCount)
                .affectedCareers(affectedCareers)
                .build();
    }
}
