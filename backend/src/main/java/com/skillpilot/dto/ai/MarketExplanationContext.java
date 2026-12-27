package com.skillpilot.dto.ai;

import lombok.Builder;
import lombok.Getter;

import java.util.Map;

@Getter
@Builder
public class MarketExplanationContext {
    private final String careerTitle;
    private final String socCode;
    private final String geography;
    private final String medianSalaryUsd;
    private final String medianSalaryLkr;
    private final String hourlyWageUsd;
    private final String totalEmployment;
    private final String projectedGrowthPct;
    private final String projectedOpenings;
    private final String liveVacanciesAdzuna;
    private final Map<String, String> provenanceMap;
    private final String primarySource;
    private final String period;
}
