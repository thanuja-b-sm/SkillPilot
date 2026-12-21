package com.skillpilot.service;

import com.skillpilot.dto.request.CareerInterestSelectionRequest;
import com.skillpilot.dto.request.UserInterestsUpdateRequest;
import com.skillpilot.dto.response.UserCareerInterestItemResponse;
import com.skillpilot.dto.response.UserInterestsResponse;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.CareerPreference;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserCareerInterest;
import com.skillpilot.entity.UserInterestDomain;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.UserCareerInterestRepository;
import com.skillpilot.repository.UserInterestDomainRepository;
import com.skillpilot.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserInterestService {

    private final UserRepository userRepository;
    private final CareerRepository careerRepository;
    private final UserInterestDomainRepository domainRepository;
    private final UserCareerInterestRepository careerInterestRepository;
    private final CompletionCalculatorService completionCalculatorService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.skillpilot.service.analytics.ProductAnalyticsService analyticsService;

    @Transactional(readOnly = true)
    public UserInterestsResponse getUserInterests(String userId) {
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("User not found with ID: " + userId);
        }

        List<String> domains = domainRepository.findByUserId(userId).stream()
                .map(UserInterestDomain::getDomain)
                .collect(Collectors.toList());

        List<UserCareerInterestItemResponse> careerInterests = careerInterestRepository.findByUserId(userId).stream()
                .map(uci -> UserCareerInterestItemResponse.builder()
                        .careerId(uci.getCareer().getId())
                        .careerTitle(uci.getCareer().getTitle())
                        .category(uci.getCareer().getCategory())
                        .preference(uci.getPreference().name())
                        .build())
                .collect(Collectors.toList());

        return UserInterestsResponse.builder()
                .domains(domains)
                .careerInterests(careerInterests)
                .build();
    }

    @Transactional
    public UserInterestsResponse updateUserInterests(String userId, UserInterestsUpdateRequest request) {
        // Concurrency protection: lock user row with PESSIMISTIC_WRITE inside @Transactional
        User user = userRepository.findByIdWithLock(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));

        if (request != null) {
            // =========================================================================
            // DOMAIN INTERESTS RECONCILIATION
            // Treat PUT request as: "Make the user's persisted state exactly equal to this request"
            // =========================================================================
            if (request.getDomains() != null) {
                // 1. Build canonical casing lookup from master careers
                Map<String, String> canonicalDomainMap = new HashMap<>();
                careerRepository.findByIsActiveTrue().stream()
                        .map(Career::getCategory)
                        .filter(Objects::nonNull)
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .forEach(cat -> canonicalDomainMap.put(cat.toLowerCase(), cat));

                // 2. Normalize input: trim, remove blanks, deduplicate, canonical capitalization
                Set<String> desiredDomains = new LinkedHashSet<>();
                for (String d : request.getDomains()) {
                    if (d != null) {
                        String trimmed = d.trim();
                        if (!trimmed.isEmpty()) {
                            String canonical = canonicalDomainMap.getOrDefault(trimmed.toLowerCase(), trimmed);
                            desiredDomains.add(canonical);
                        }
                    }
                }

                // 3. Load ALL currently persisted domain rows for the user BEFORE creating any new entity
                List<UserInterestDomain> existingDomains = domainRepository.findByUserId(userId);

                // 4. Build map: domain (case-insensitive canonical key) -> existing entity
                Map<String, UserInterestDomain> existingByCanonical = new HashMap<>();
                for (UserInterestDomain entity : existingDomains) {
                    String key = canonicalDomainMap.getOrDefault(entity.getDomain().trim().toLowerCase(), entity.getDomain().trim());
                    existingByCanonical.put(key, entity);
                }

                // 5. Determine: existingToKeep, existingToDelete, domainsToInsert
                List<UserInterestDomain> existingToDelete = new ArrayList<>();
                for (UserInterestDomain entity : existingDomains) {
                    String key = canonicalDomainMap.getOrDefault(entity.getDomain().trim().toLowerCase(), entity.getDomain().trim());
                    if (!desiredDomains.contains(key)) {
                        existingToDelete.add(entity);
                    }
                }

                List<String> domainsToInsert = new ArrayList<>();
                for (String desired : desiredDomains) {
                    if (!existingByCanonical.containsKey(desired)) {
                        domainsToInsert.add(desired);
                    }
                }

                // 6. Delete rows no longer present in desired state and flush immediately
                if (!existingToDelete.isEmpty()) {
                    domainRepository.deleteAll(existingToDelete);
                    domainRepository.flush();
                }

                // 7. Reuse existing entities for all domains already present (update casing if needed)
                for (String desired : desiredDomains) {
                    UserInterestDomain existing = existingByCanonical.get(desired);
                    if (existing != null && !desired.equals(existing.getDomain())) {
                        existing.setDomain(desired);
                        domainRepository.save(existing);
                    }
                }

                // 8. Only create NEW UserInterestDomain entities for domains genuinely absent from persisted state
                if (!domainsToInsert.isEmpty()) {
                    List<UserInterestDomain> toInsert = new ArrayList<>();
                    for (String domainName : domainsToInsert) {
                        toInsert.add(UserInterestDomain.builder()
                                .id(UUID.randomUUID().toString())
                                .user(user)
                                .domain(domainName)
                                .source(com.skillpilot.entity.EvidenceSource.USER_PROVIDED)
                                .confidence(com.skillpilot.entity.EvidenceConfidence.HIGH)
                                .build());
                    }
                    domainRepository.saveAll(toInsert);
                    // 9. Flush domain reconciliation completely BEFORE starting career-preference reconciliation
                    domainRepository.flush();
                }
            }

            // =========================================================================
            // CAREER PREFERENCE RECONCILIATION
            // Invariant: UNIQUE(user_id, career_id) must always hold.
            // =========================================================================
            if (request.getCareerInterests() != null) {
                // 1. Normalize/deduplicate career IDs
                Map<String, CareerInterestSelectionRequest> desiredCareers = new LinkedHashMap<>();
                for (CareerInterestSelectionRequest item : request.getCareerInterests()) {
                    if (item != null && item.getCareerId() != null && !item.getCareerId().isBlank()) {
                        desiredCareers.put(item.getCareerId().trim(), item);
                    }
                }

                // 2. Load existing user career-interest rows for the user once
                List<UserCareerInterest> existingCareerInterests = careerInterestRepository.findByUserId(userId);
                Map<String, UserCareerInterest> existingMap = new HashMap<>();
                for (UserCareerInterest uci : existingCareerInterests) {
                    existingMap.put(uci.getCareer().getId(), uci);
                }

                // 3. Delete career preference rows that are no longer present in desired state
                List<UserCareerInterest> toDelete = new ArrayList<>();
                for (UserCareerInterest existing : existingCareerInterests) {
                    if (!desiredCareers.containsKey(existing.getCareer().getId())) {
                        toDelete.add(existing);
                    }
                }
                if (!toDelete.isEmpty()) {
                    careerInterestRepository.deleteAll(toDelete);
                    careerInterestRepository.flush();
                }

                // 4. Batch fetch any newly referenced careers
                Set<String> neededCareerIds = new HashSet<>();
                for (String careerId : desiredCareers.keySet()) {
                    if (!existingMap.containsKey(careerId)) {
                        neededCareerIds.add(careerId);
                    }
                }

                Map<String, Career> careerMasterMap = neededCareerIds.isEmpty() ? Collections.emptyMap() :
                        careerRepository.findAllById(neededCareerIds).stream()
                                .collect(Collectors.toMap(Career::getId, c -> c));

                // 5. Update existing preference or insert new entity (never insert duplicates)
                List<UserCareerInterest> toSave = new ArrayList<>();
                for (Map.Entry<String, CareerInterestSelectionRequest> entry : desiredCareers.entrySet()) {
                    String careerId = entry.getKey();
                    CareerInterestSelectionRequest item = entry.getValue();
                    CareerPreference pref = CareerPreference.fromString(item.getPreference());

                    UserCareerInterest existing = existingMap.get(careerId);
                    if (existing != null) {
                        if (existing.getPreference() != pref) {
                            existing.setPreference(pref);
                        }
                        existing.setSource(com.skillpilot.entity.EvidenceSource.USER_PROVIDED);
                        existing.setConfidence(com.skillpilot.entity.EvidenceConfidence.HIGH);
                        toSave.add(existing);
                    } else {
                        Career career = careerMasterMap.get(careerId);
                        if (career != null) {
                            UserCareerInterest newEntity = UserCareerInterest.builder()
                                    .id(UUID.randomUUID().toString())
                                    .user(user)
                                    .career(career)
                                    .preference(pref)
                                    .source(com.skillpilot.entity.EvidenceSource.USER_PROVIDED)
                                    .confidence(com.skillpilot.entity.EvidenceConfidence.HIGH)
                                    .build();
                            toSave.add(newEntity);
                        }
                    }
                }

                if (!toSave.isEmpty()) {
                    careerInterestRepository.saveAll(toSave);
                    careerInterestRepository.flush();
                }
            }
        }

        // Recalculate user completion percentage
        user.setCompletionPercentage(completionCalculatorService.calculateCompletionPercentage(user));
        userRepository.save(user);

        if (analyticsService != null) {
            try {
                analyticsService.recordEvent(
                        com.skillpilot.service.analytics.ProductEventTaxonomy.INTERESTS_UPDATED,
                        userId,
                        "BACKEND",
                        "DISCOVERY",
                        "USER",
                        userId,
                        java.util.Map.of("completionPercentage", user.getCompletionPercentage() != null ? user.getCompletionPercentage() : 0),
                        null,
                        null
                );
                if (user.getCompletionPercentage() != null && user.getCompletionPercentage() >= 80) {
                    analyticsService.recordEvent(
                            com.skillpilot.service.analytics.ProductEventTaxonomy.DISCOVERY_COMPLETED,
                            userId,
                            "BACKEND",
                            "DISCOVERY",
                            "USER",
                            userId,
                            null,
                            null,
                            null
                    );
                }
            } catch (Exception ignored) {}
        }

        return getUserInterests(userId);
    }
}
