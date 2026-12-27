package com.skillpilot.dto.response;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerMarketProfileResponse {

    private String careerId;
    private String careerTitle;
    private String geography; // LK, US, GLOBAL
    private String currency; // LKR, USD, etc.
    private Boolean availability;

    // 1. Demand Intelligence
    private String demandLevel; // RISING, STABLE, DECLINING, INSUFFICIENT_DATA
    private Double currentJobPostings;
    private String postingTrend;

    // 2. Compensation Intelligence
    private Double medianSalary;
    private Double salaryRangeLow;
    private Double salaryRangeHigh;
    private String salaryPeriod; // MONTHLY, ANNUAL
    private String salaryStatus; // AVAILABLE, UNKNOWN

    // 3. Employment & Growth Intelligence
    private Double employmentCount;
    private Double observedGrowthRate; // Observed %
    private Double projectedGrowthRate; // Projected %
    private Double projectedAnnualOpenings;

    // 4. In-Demand Skills & Employers
    private List<MarketSkillDemandItem> topSkills;
    private List<String> topEmployers;

    // 5. Metadata, Provenance & Freshness
    private String confidence; // HIGH, MEDIUM, LOW, INSUFFICIENT_DATA
    private String coverage; // SUPPORTED, PARTIAL, UNAVAILABLE
    private LocalDateTime lastUpdated;
    private String primarySource;
    private List<SourceAttributionItem> sources;

    // 6. Explicit Metric Provenance & Data Classification
    private String medianSalaryProvenance; // OBSERVED, UNAVAILABLE
    private String employmentProvenance; // OBSERVED, UNAVAILABLE
    private String projectedGrowthProvenance; // PROJECTED, UNAVAILABLE
    private String projectedOpeningsProvenance; // PROJECTED, UNAVAILABLE
    private String vacancyProvenance; // LIVE, UNAVAILABLE
    private String dataClassification; // LIVE_PROVIDER, OFFICIAL_BULK_DATA, ADMIN_IMPORTED

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class MarketSkillDemandItem {
        private String skillId;
        private String skillName;
        private Integer requestCount;
        private Double demandShare;
        private String source;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SourceAttributionItem {
        private String source;
        private String displayName;
        private String release;
        private String metric;
        private String attribution;
        private String methodology;
    }
}
