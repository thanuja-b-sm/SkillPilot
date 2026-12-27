package com.skillpilot.service.market;

import com.skillpilot.dto.request.MarketObservationCreateRequest;
import com.skillpilot.dto.response.CareerMarketProfileResponse;
import com.skillpilot.dto.response.MarketObservationResponse;
import com.skillpilot.entity.*;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service managing labor market intelligence, career market profiles, and historical observations.
 *
 * CRITICAL ARCHITECTURAL RULES:
 * 1. Historical observations are append-only. New releases insert new observations; older ones are never mutated.
 * 2. Active Phase 2 sources: O*NET 31.1 (occupation taxonomy) and BLS (US May 2025 OEWS & 2025-2035 Projections).
 * 3. Sri Lanka DCS is deferred; ESCO, Adzuna, and ILOSTAT are retired (historical provenance preserved).
 * 4. Synthetic DEVELOPMENT_FIXTURE rows are excluded from student-facing authoritative profiles.
 * 5. No cross-geography fallback (US data is never substituted for LK or global), no fabricated employers or defaults.
 * 6. Error isolation: External provider failures never break core student workflows.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MarketIntelligenceService {

    private final MarketObservationRepository observationRepository;
    private final MarketSkillDemandRepository skillDemandRepository;
    private final MarketSourceMetadataRepository sourceMetadataRepository;
    private final CareerExternalMappingRepository mappingRepository;
    private final CareerRepository careerRepository;

    @Transactional
    public CareerMarketProfileResponse getCareerMarketProfile(String careerId, String requestedGeography) {
        Career career = careerRepository.findById(careerId)
                .orElseThrow(() -> new ResourceNotFoundException("Career", "id", careerId));

        String geo = (requestedGeography != null && !requestedGeography.isBlank()) ?
                requestedGeography.toUpperCase() : "US";

        List<MarketObservation> allObservations = observationRepository
                .findByCareerIdAndGeographyOrderByRetrievedAtDesc(careerId, geo);

        // Exclude synthetic development fixtures from student-facing authoritative metrics.
        // Never silently fall back across geographies (e.g. US -> GLOBAL or LK -> US).
        List<MarketObservation> observations = allObservations.stream()
                .filter(o -> !Boolean.TRUE.equals(o.getIsSyntheticFixture())
                        && !"DEVELOPMENT_FIXTURE".equalsIgnoreCase(o.getDataClassification()))
                .collect(Collectors.toList());

        if (observations.isEmpty()) {
            boolean fixtureOnly = !allObservations.isEmpty();
            // Truthful report: No official data fabricated
            return CareerMarketProfileResponse.builder()
                    .careerId(career.getId())
                    .careerTitle(career.getTitle())
                    .geography(geo)
                    .availability(false)
                    .coverage("UNAVAILABLE")
                    .confidence("INSUFFICIENT_DATA")
                    .demandLevel("INSUFFICIENT_DATA")
                    .salaryStatus("UNKNOWN")
                    .medianSalaryProvenance("UNAVAILABLE")
                    .employmentProvenance("UNAVAILABLE")
                    .projectedGrowthProvenance("UNAVAILABLE")
                    .projectedOpeningsProvenance("UNAVAILABLE")
                    .vacancyProvenance("UNAVAILABLE")
                    .dataClassification(fixtureOnly ? "DEVELOPMENT_FIXTURE" : "UNAVAILABLE")
                    .topSkills(Collections.emptyList())
                    .topEmployers(Collections.emptyList())
                    .sources(Collections.emptyList())
                    .build();
        }

        // 1. Compensation Intelligence (never fabricate currency or period when missing)
        Optional<MarketObservation> medSal = findLatestMetric(observations, "MEDIAN_SALARY");
        Optional<MarketObservation> lowSal = findLatestMetric(observations, "SALARY_RANGE_LOW");
        Optional<MarketObservation> highSal = findLatestMetric(observations, "SALARY_RANGE_HIGH");

        Double medianSalary = medSal.map(MarketObservation::getNumericValue).orElse(null);
        Double rangeLow = lowSal.map(MarketObservation::getNumericValue).orElse(null);
        Double rangeHigh = highSal.map(MarketObservation::getNumericValue).orElse(null);
        String currency = medSal.map(MarketObservation::getCurrency).orElse(null);
        String salPeriod = medSal.map(MarketObservation::getUnit).orElse(null);

        // 2. Demand & Vacancy Intelligence (never default to STABLE or RISING without evidence)
        Optional<MarketObservation> postObs = findLatestMetric(observations, "CURRENT_JOB_POSTINGS");
        Optional<MarketObservation> postTrend = findLatestMetric(observations, "JOB_POSTING_TREND");
        Optional<MarketObservation> empTrend = findLatestMetric(observations, "EMPLOYMENT_TREND");

        // Strict rule for Sri Lanka: Live vacancies are UNAVAILABLE
        Double currentPostings = "LK".equalsIgnoreCase(geo) ? null : postObs.map(MarketObservation::getNumericValue).orElse(null);
        String demandLevel;
        if ("LK".equalsIgnoreCase(geo)) {
            demandLevel = empTrend.map(MarketObservation::getTextValue)
                    .filter(v -> v != null && !v.isBlank())
                    .orElse("INSUFFICIENT_DATA");
        } else {
            demandLevel = postObs.map(MarketObservation::getTextValue)
                    .filter(v -> v != null && !v.isBlank())
                    .or(() -> postTrend.map(MarketObservation::getTextValue).filter(v -> v != null && !v.isBlank()))
                    .orElse("INSUFFICIENT_DATA");
        }

        // 3. Employment & Growth Intelligence
        Optional<MarketObservation> empObs = findLatestMetric(observations, "EMPLOYMENT_COUNT");
        Optional<MarketObservation> projGrowth = findLatestMetric(observations, "PROJECTED_GROWTH");
        Optional<MarketObservation> projOpenings = findLatestMetric(observations, "PROJECTED_ANNUAL_OPENINGS");

        Double employmentCount = empObs.map(MarketObservation::getNumericValue).orElse(null);
        Double observedGrowth = empTrend.map(MarketObservation::getNumericValue).orElse(null);
        Double projectedGrowth = projGrowth.map(MarketObservation::getNumericValue).orElse(null);
        Double projectedAnnualOpenings = projOpenings.map(MarketObservation::getNumericValue).orElse(null);

        // 4. In-Demand Skills (matching requested geography only)
        List<MarketSkillDemand> skills = skillDemandRepository.findByCareerIdOrderByDemandShareDesc(careerId).stream()
                .filter(s -> geo.equalsIgnoreCase(s.getGeography()))
                .collect(Collectors.toList());
        List<CareerMarketProfileResponse.MarketSkillDemandItem> topSkills = skills.stream()
                .map(s -> CareerMarketProfileResponse.MarketSkillDemandItem.builder()
                        .skillId(s.getSkill() != null ? s.getSkill().getId() : null)
                        .skillName(s.getSkillName())
                        .requestCount(s.getRequestCount())
                        .demandShare(s.getDemandShare())
                        .source(s.getSource())
                        .build())
                .collect(Collectors.toList());

        // 5. Source Attribution & Honest Confidence (derived from actual observations, never hardcoded HIGH)
        Set<String> sourceNames = observations.stream().map(MarketObservation::getSource).collect(Collectors.toSet());
        List<CareerMarketProfileResponse.SourceAttributionItem> attributions = new ArrayList<>();
        for (String sn : sourceNames) {
            sourceMetadataRepository.findBySource(sn).ifPresent(m -> {
                attributions.add(CareerMarketProfileResponse.SourceAttributionItem.builder()
                        .source(m.getSource())
                        .displayName(m.getDisplayName())
                        .release(m.getCurrentRelease())
                        .attribution(m.getAttributionText())
                        .build());
            });
        }

        String primarySource = attributions.isEmpty()
                ? (sourceNames.isEmpty() ? "UNAVAILABLE" : String.join(", ", sourceNames))
                : attributions.stream()
                    .map(CareerMarketProfileResponse.SourceAttributionItem::getDisplayName)
                    .collect(Collectors.joining(", "));

        // Never fabricate employer lists
        List<String> topEmployers = Collections.emptyList();

        String confidence = deriveConfidence(observations);

        // 6. Explicit Metric Provenance & Data Classification
        String medianSalaryProv = medianSalary != null
                ? (Boolean.TRUE.equals(medSal.map(MarketObservation::getIsProjection).orElse(false)) ? "PROJECTED" : "OBSERVED")
                : "UNAVAILABLE";
        String employmentProv = employmentCount != null ? "OBSERVED" : "UNAVAILABLE";
        String projGrowthProv = projectedGrowth != null ? "PROJECTED" : "UNAVAILABLE";
        String projOpeningsProv = projectedAnnualOpenings != null ? "PROJECTED" : "UNAVAILABLE";
        String vacancyProv = currentPostings != null ? "LIVE" : "UNAVAILABLE";

        String classification = observations.stream()
                .map(MarketObservation::getDataClassification)
                .filter(c -> c != null && !c.isBlank())
                .findFirst()
                .orElse("UNVERIFIED");

        return CareerMarketProfileResponse.builder()
                .careerId(career.getId())
                .careerTitle(career.getTitle())
                .geography(geo)
                .currency(currency)
                .availability(true)
                .coverage(medianSalary != null && employmentCount != null ? "SUPPORTED" : "PARTIAL")
                .confidence(confidence)
                .demandLevel(demandLevel)
                .currentJobPostings(currentPostings)
                .postingTrend(demandLevel)
                .medianSalary(medianSalary)
                .salaryRangeLow(rangeLow)
                .salaryRangeHigh(rangeHigh)
                .salaryPeriod(salPeriod)
                .salaryStatus(medianSalary != null ? "AVAILABLE" : "UNKNOWN")
                .employmentCount(employmentCount)
                .observedGrowthRate(observedGrowth)
                .projectedGrowthRate(projectedGrowth)
                .projectedAnnualOpenings(projectedAnnualOpenings)
                .medianSalaryProvenance(medianSalaryProv)
                .employmentProvenance(employmentProv)
                .projectedGrowthProvenance(projGrowthProv)
                .projectedOpeningsProvenance(projOpeningsProv)
                .vacancyProvenance(vacancyProv)
                .dataClassification(classification)
                .topSkills(topSkills)
                .topEmployers(topEmployers)
                .lastUpdated(observations.get(0).getRetrievedAt())
                .primarySource(primarySource)
                .sources(attributions)
                .build();
    }

    @Transactional(readOnly = true)
    public List<MarketObservationResponse> getHistoricalObservations(String careerId) {
        return observationRepository.findByCareerIdOrderByRetrievedAtDesc(careerId).stream()
                .map(this::toObservationResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public MarketObservationResponse recordObservation(MarketObservationCreateRequest req) {
        Career career = careerRepository.findById(req.getCareerId())
                .orElseThrow(() -> new ResourceNotFoundException("Career", "id", req.getCareerId()));

        MarketObservation obs = MarketObservation.builder()
                .id(UUID.randomUUID().toString())
                .career(career)
                .source(req.getSource().toUpperCase())
                .metricType(req.getMetricType().toUpperCase())
                .numericValue(req.getNumericValue())
                .textValue(req.getTextValue())
                .unit(req.getUnit())
                .currency(req.getCurrency())
                .geography(req.getGeography() != null ? req.getGeography().toUpperCase() : "GLOBAL")
                .periodStart(req.getPeriodStart())
                .periodEnd(req.getPeriodEnd())
                .sampleSize(req.getSampleSize())
                .coverage(req.getCoverage())
                .methodology(req.getMethodology())
                .confidence(req.getConfidence() != null ? req.getConfidence() : "HIGH")
                .isProjection(Boolean.TRUE.equals(req.getIsProjection()))
                .retrievedAt(LocalDateTime.now())
                .build();

        obs = observationRepository.save(obs);
        log.info("Recorded new immutable market observation [{}] for career [{}] metric [{}]",
                obs.getId(), career.getId(), obs.getMetricType());

        return toObservationResponse(obs);
    }

    private String deriveConfidence(List<MarketObservation> observations) {
        if (observations.isEmpty()) {
            return "INSUFFICIENT_DATA";
        }
        boolean hasInsufficient = observations.stream().anyMatch(o -> "INSUFFICIENT_DATA".equalsIgnoreCase(o.getConfidence()));
        if (hasInsufficient) return "INSUFFICIENT_DATA";
        boolean hasLow = observations.stream().anyMatch(o -> "LOW".equalsIgnoreCase(o.getConfidence()));
        if (hasLow) return "LOW";
        boolean hasMedium = observations.stream().anyMatch(o -> "MEDIUM".equalsIgnoreCase(o.getConfidence()));
        if (hasMedium) return "MEDIUM";
        boolean hasHigh = observations.stream().anyMatch(o -> "HIGH".equalsIgnoreCase(o.getConfidence()));
        return hasHigh ? "HIGH" : "INSUFFICIENT_DATA";
    }

    private Optional<MarketObservation> findLatestMetric(List<MarketObservation> observations, String metricType) {
        return observations.stream()
                .filter(o -> metricType.equalsIgnoreCase(o.getMetricType()))
                .findFirst();
    }

    private MarketObservationResponse toObservationResponse(MarketObservation obs) {
        return MarketObservationResponse.builder()
                .id(obs.getId())
                .careerId(obs.getCareer().getId())
                .careerTitle(obs.getCareer().getTitle())
                .source(obs.getSource())
                .sourceExternalId(obs.getSourceExternalId())
                .sourceVersion(obs.getSourceVersion())
                .metricType(obs.getMetricType())
                .numericValue(obs.getNumericValue())
                .textValue(obs.getTextValue())
                .unit(obs.getUnit())
                .currency(obs.getCurrency())
                .geography(obs.getGeography())
                .periodStart(obs.getPeriodStart())
                .periodEnd(obs.getPeriodEnd())
                .sampleSize(obs.getSampleSize())
                .coverage(obs.getCoverage())
                .methodology(obs.getMethodology())
                .confidence(obs.getConfidence())
                .isProjection(obs.getIsProjection())
                .dataClassification(obs.getDataClassification())
                .isSyntheticFixture(obs.getIsSyntheticFixture())
                .retrievedAt(obs.getRetrievedAt())
                .build();
    }
}
