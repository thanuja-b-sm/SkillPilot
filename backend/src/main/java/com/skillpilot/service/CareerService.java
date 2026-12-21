package com.skillpilot.service;

import com.skillpilot.dto.request.CareerRequest;
import com.skillpilot.dto.response.CareerRequirementResponse;
import com.skillpilot.dto.response.CareerResponse;
import com.skillpilot.entity.Career;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.SkillRepository;
import com.skillpilot.repository.CareerSkillRequirementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

import com.skillpilot.dto.response.CareerCategoryResponse;
import com.skillpilot.dto.response.CareerImpactResponse;
import com.skillpilot.repository.CareerMatchResultRepository;
import com.skillpilot.repository.RoadmapRepository;

@Service
@RequiredArgsConstructor
public class CareerService {

    private final CareerRepository careerRepository;
    private final SkillRepository skillRepository;
    private final CareerSkillRequirementRepository requirementRepository;
    private final CareerMatchResultRepository matchResultRepository;
    private final RoadmapRepository roadmapRepository;
    private final CareerMapper careerMapper;

    @Transactional(readOnly = true)
    public List<CareerResponse> getActiveCareers() {
        return careerRepository.findByIsActiveTrue().stream()
                .map(careerMapper::toCareerResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<CareerCategoryResponse> getActiveCategories() {
        List<Career> activeCareers = careerRepository.findByIsActiveTrue();
        Map<String, List<Career>> grouped = activeCareers.stream()
                .filter(c -> c.getCategory() != null && !c.getCategory().isBlank())
                .collect(Collectors.groupingBy(Career::getCategory, TreeMap::new, Collectors.toList()));

        List<CareerCategoryResponse> responses = new ArrayList<>();
        for (Map.Entry<String, List<Career>> entry : grouped.entrySet()) {
            String category = entry.getKey();
            List<Career> careersInCat = new ArrayList<>(entry.getValue());

            // Support cross-domain discovery: Data Scientist bridges Data & Analytics and AI & Machine Learning
            if ("data & analytics".equalsIgnoreCase(category)) {
                activeCareers.stream()
                        .filter(c -> "data-scientist".equalsIgnoreCase(c.getId()) && !careersInCat.contains(c))
                        .findFirst()
                        .ifPresent(careersInCat::add);
            }

            Set<String> exampleRoles = new LinkedHashSet<>();
            for (Career c : careersInCat) {
                if (c.getTypicalRoles() != null) {
                    exampleRoles.addAll(c.getTypicalRoles());
                }
            }

            List<String> titles = careersInCat.stream()
                    .map(Career::getTitle)
                    .collect(Collectors.toList());

            responses.add(CareerCategoryResponse.builder()
                    .name(category)
                    .careerCount(careersInCat.size())
                    .exampleRoles(new ArrayList<>(exampleRoles).stream().limit(5).collect(Collectors.toList()))
                    .careerTitles(titles)
                    .build());
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<CareerResponse> getActiveCareersByCategories(List<String> categories) {
        if (categories == null || categories.isEmpty()) {
            return getActiveCareers();
        }
        Set<String> catSet = categories.stream()
                .filter(c -> c != null && !c.isBlank())
                .map(String::trim)
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        return careerRepository.findByIsActiveTrue().stream()
                .filter(c -> {
                    if (c.getCategory() == null) return false;
                    String cat = c.getCategory().trim().toLowerCase();
                    if (catSet.contains(cat)) return true;
                    // Support cross-domain affinity: Data Scientist bridges Data & Analytics and AI & Machine Learning
                    if ("data-scientist".equalsIgnoreCase(c.getId())) {
                        return catSet.contains("data & analytics") || catSet.contains("ai & machine learning");
                    }
                    return false;
                })
                .map(careerMapper::toCareerResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public CareerResponse getCareerById(String id) {
        Career career = careerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Career", "id", id));

        if (Boolean.FALSE.equals(career.getIsActive())) {
            throw new ResourceNotFoundException("Career", "id", id);
        }

        return careerMapper.toCareerResponse(career);
    }

    @Transactional(readOnly = true)
    public List<CareerRequirementResponse> getSkillsForCareer(String careerId) {
        Career career = careerRepository.findById(careerId)
                .orElseThrow(() -> new ResourceNotFoundException("Career", "id", careerId));
        if (Boolean.FALSE.equals(career.getIsActive())) {
            throw new ResourceNotFoundException("Career", "id", careerId);
        }
        return requirementRepository.findByCareerId(careerId).stream()
                .filter(req -> req.getSkill() != null && Boolean.TRUE.equals(req.getSkill().getIsActive()))
                .map(careerMapper::toCareerRequirementResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<CareerResponse> getAllCareersAdmin() {
        return getAllCareersAdmin(null, null);
    }

    @Transactional(readOnly = true)
    public List<CareerResponse> getAllCareersAdmin(String search, Boolean active) {
        return careerRepository.findAll().stream()
                .filter(c -> active == null || active.equals(c.getIsActive()))
                .filter(c -> search == null || search.isBlank() ||
                        (c.getTitle() != null && c.getTitle().toLowerCase().contains(search.toLowerCase())) ||
                        (c.getCategory() != null && c.getCategory().toLowerCase().contains(search.toLowerCase())))
                .map(careerMapper::toCareerResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public CareerResponse activateCareer(String id) {
        Career career = careerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Career", "id", id));
        career.setIsActive(true);
        Career saved = careerRepository.save(career);
        return careerMapper.toCareerResponse(saved);
    }

    @Transactional
    public CareerResponse createCareer(CareerRequest req) {
        String id = (req.getId() != null && !req.getId().isBlank()) ? req.getId() : UUID.randomUUID().toString();

        Career career = Career.builder()
                .id(id)
                .title(req.getTitle())
                .category(req.getCategory())
                .description(req.getDescription())
                .isActive(req.getIsActive() != null ? req.getIsActive() : true)
                .typicalRoles(req.getTypicalRoles() != null ? new ArrayList<>(req.getTypicalRoles()) : new ArrayList<>())
                .recommendedPrerequisites(req.getRecommendedPrerequisites() != null ? new ArrayList<>(req.getRecommendedPrerequisites()) : new ArrayList<>())
                .build();

        Career saved = careerRepository.save(career);
        return careerMapper.toCareerResponse(saved);
    }

    @Transactional
    public CareerResponse updateCareer(String id, CareerRequest req) {
        Career career = careerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Career", "id", id));

        career.setTitle(req.getTitle());
        career.setCategory(req.getCategory());

        if (req.getDescription() != null) career.setDescription(req.getDescription());
        if (req.getIsActive() != null) career.setIsActive(req.getIsActive());

        if (req.getTypicalRoles() != null) {
            career.setTypicalRoles(new ArrayList<>(req.getTypicalRoles()));
        }
        if (req.getRecommendedPrerequisites() != null) {
            career.setRecommendedPrerequisites(new ArrayList<>(req.getRecommendedPrerequisites()));
        }

        Career saved = careerRepository.save(career);
        return careerMapper.toCareerResponse(saved);
    }

    @Transactional
    public void deleteCareer(String id) {
        Career career = careerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Career", "id", id));

        // Soft deactivation to preserve historical match records
        career.setIsActive(false);
        careerRepository.save(career);
    }

    @Transactional
    public CareerResponse addRequirement(String careerId, com.skillpilot.dto.request.CareerSkillRequirementRequest req) {
        Career career = careerRepository.findById(careerId)
                .orElseThrow(() -> new ResourceNotFoundException("Career", "id", careerId));
        com.skillpilot.entity.Skill skill = skillRepository.findById(req.getSkillId())
                .orElseThrow(() -> new ResourceNotFoundException("Skill", "id", req.getSkillId()));

        if (req.getRequiredLevel() < 1 || req.getRequiredLevel() > 5) {
            throw new com.skillpilot.exception.BadRequestException("Required skill level must be between 1 and 5");
        }

        com.skillpilot.entity.CareerSkillRequirement reqEntity = requirementRepository.findByCareerIdAndSkillId(careerId, req.getSkillId())
                .orElseGet(() -> com.skillpilot.entity.CareerSkillRequirement.builder()
                        .id(UUID.randomUUID().toString())
                        .career(career)
                        .skill(skill)
                        .build());

        reqEntity.setRequiredLevel(req.getRequiredLevel());
        reqEntity.setIsEssential(req.getIsEssential() != null ? req.getIsEssential() : false);
        requirementRepository.save(reqEntity);

        return careerMapper.toCareerResponse(careerRepository.findById(careerId).orElse(career));
    }

    @Transactional
    public CareerResponse updateRequirement(String requirementId, com.skillpilot.dto.request.CareerSkillRequirementRequest req) {
        com.skillpilot.entity.CareerSkillRequirement reqEntity = requirementRepository.findById(requirementId)
                .orElseThrow(() -> new ResourceNotFoundException("CareerRequirement", "id", requirementId));

        if (req.getRequiredLevel() != null) {
            if (req.getRequiredLevel() < 1 || req.getRequiredLevel() > 5) {
                throw new com.skillpilot.exception.BadRequestException("Required skill level must be between 1 and 5");
            }
            reqEntity.setRequiredLevel(req.getRequiredLevel());
        }
        if (req.getIsEssential() != null) {
            reqEntity.setIsEssential(req.getIsEssential());
        }

        requirementRepository.save(reqEntity);
        return careerMapper.toCareerResponse(reqEntity.getCareer());
    }

    @Transactional
    public void deleteRequirement(String requirementId) {
        com.skillpilot.entity.CareerSkillRequirement reqEntity = requirementRepository.findById(requirementId)
                .orElseThrow(() -> new ResourceNotFoundException("CareerRequirement", "id", requirementId));
        requirementRepository.delete(reqEntity);
    }

    @Transactional(readOnly = true)
    public CareerImpactResponse getCareerImpact(String careerId) {
        Career career = careerRepository.findById(careerId)
                .orElseThrow(() -> new ResourceNotFoundException("Career", "id", careerId));

        List<com.skillpilot.entity.CareerSkillRequirement> reqs = requirementRepository.findByCareerId(careerId);
        int requiredSkillCount = reqs.size();
        int essentialSkillCount = (int) reqs.stream().filter(r -> Boolean.TRUE.equals(r.getIsEssential())).count();
        List<String> requiredSkillNames = reqs.stream()
                .map(r -> r.getSkill().getName())
                .collect(Collectors.toList());

        long activeMatchResultCount = matchResultRepository.countByCareerId(careerId);
        long activeRoadmapCount = roadmapRepository.countByCareerId(careerId);

        boolean isConfigurationComplete = requiredSkillCount > 0 && Boolean.TRUE.equals(career.getIsActive());

        return CareerImpactResponse.builder()
                .careerId(career.getId())
                .title(career.getTitle())
                .category(career.getCategory())
                .isActive(Boolean.TRUE.equals(career.getIsActive()))
                .requiredSkillCount(requiredSkillCount)
                .essentialSkillCount(essentialSkillCount)
                .activeMatchResultCount((int) activeMatchResultCount)
                .activeRoadmapCount((int) activeRoadmapCount)
                .isConfigurationComplete(isConfigurationComplete)
                .requiredSkillNames(requiredSkillNames)
                .build();
    }


}
