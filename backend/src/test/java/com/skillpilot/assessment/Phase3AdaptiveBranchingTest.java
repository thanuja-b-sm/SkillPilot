package com.skillpilot.assessment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.entity.assessment.PgAdaptiveRule;
import com.skillpilot.entity.assessment.PgAssessmentItem;
import com.skillpilot.service.assessment.AdaptiveBranchingEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pure unit tests for AdaptiveBranchingEngine covering:
 * - LOW_COVERAGE_DIMENSION triggers ONLY for exact 2/3 Level 1 answers (never 0/3 or 1/3).
 * - TOP_DIMENSION_TIE triggers when top two eligible dimensions are within <= 5 points.
 * - HIGH_AMBIGUITY_SPREAD triggers when top three eligible dimensions span <= 10 points.
 * - Overlapping rules evaluate in ascending priority order, deduplicate target items, and cap at 12.
 * - Already-answered Level 1 item codes are never repeated.
 */
class Phase3AdaptiveBranchingTest {

    private AdaptiveBranchingEngine engine;
    private List<PgAdaptiveRule> rules;
    private List<PgAssessmentItem> level2Items;

    @BeforeEach
    void setUp() {
        engine = new AdaptiveBranchingEngine(new ObjectMapper());

        rules = List.of(
                PgAdaptiveRule.builder()
                        .id("r-amb").ruleCode("RULE_HIGH_AMBIGUITY").priority(30)
                        .triggerType(AssessmentEnums.TriggerType.HIGH_AMBIGUITY_SPREAD)
                        .conditionJson("{\"maxTop3SpreadPoints\":10.0}")
                        .description("Your top interests are fairly close together.")
                        .isActive(true).build(),
                PgAdaptiveRule.builder()
                        .id("r-low").ruleCode("RULE_LOW_COVERAGE").priority(10)
                        .triggerType(AssessmentEnums.TriggerType.LOW_COVERAGE_DIMENSION)
                        .conditionJson("{\"exactLevel1Answered\":2}")
                        .description("A couple more questions will refine a partially answered area.")
                        .isActive(true).build(),
                PgAdaptiveRule.builder()
                        .id("r-tie").ruleCode("RULE_TOP_TIE").priority(20)
                        .triggerType(AssessmentEnums.TriggerType.TOP_DIMENSION_TIE)
                        .conditionJson("{\"maxGapPoints\":5.0}")
                        .description("Your top two interest areas are very close.")
                        .isActive(true).build()
        );

        level2Items = new ArrayList<>();
        int order = 1;
        for (String dim : List.of("R", "I", "A", "S", "E", "C")) {
            for (int n = 1; n <= 2; n++) {
                level2Items.add(PgAssessmentItem.builder()
                        .id("l2-" + dim + "-" + n)
                        .itemCode("L2-" + dim + "-" + n)
                        .level(AssessmentEnums.AssessmentLevel.LEVEL_2)
                        .constructDomain(AssessmentEnums.ConstructDomain.RIASEC)
                        .dimensionCode(dim)
                        .displayOrder(order++)
                        .isActive(true)
                        .build());
            }
        }
    }

    @Test
    void lowCoverageTriggersOnlyForExactTwoOfThreeNotZeroOrOne() {
        Map<String, BigDecimal> scores = new LinkedHashMap<>();
        scores.put("R", new BigDecimal("85.00"));
        scores.put("I", new BigDecimal("65.00"));
        scores.put("A", null); // 1/3 answered -> ineligible
        scores.put("S", null); // 0/3 answered -> ineligible
        scores.put("E", new BigDecimal("40.00"));
        scores.put("C", new BigDecimal("50.00"));

        Map<String, Integer> l1Counts = Map.of("R", 3, "I", 3, "A", 1, "S", 0, "E", 3, "C", 2);

        var res = engine.evaluate(rules, level2Items, scores, l1Counts, Set.of());

        assertThat(res.recommended()).isTrue();
        assertThat(res.triggeredRuleCodes()).containsExactly("RULE_LOW_COVERAGE");
        assertThat(res.assignedItemCodes()).containsExactly("L2-C-1", "L2-C-2");
    }

    @Test
    void clearWinnerWithFullCoverageReturnsNoRecommendation() {
        Map<String, BigDecimal> scores = Map.of(
                "R", new BigDecimal("40.00"),
                "I", new BigDecimal("90.00"),
                "A", new BigDecimal("70.00"),
                "S", new BigDecimal("35.00"),
                "E", new BigDecimal("50.00"),
                "C", new BigDecimal("60.00"));
        Map<String, Integer> l1Counts = Map.of("R", 3, "I", 3, "A", 3, "S", 3, "E", 3, "C", 3);

        var res = engine.evaluate(rules, level2Items, scores, l1Counts, Set.of());

        assertThat(res.recommended()).isFalse();
        assertThat(res.assignedItemCodes()).isEmpty();
        assertThat(res.triggeredRuleCodes()).isEmpty();
    }

    @Test
    void overlappingTieAndAmbiguityEvaluateInPriorityOrderAndDeduplicate() {
        Map<String, BigDecimal> scores = Map.of(
                "R", new BigDecimal("30.00"),
                "I", new BigDecimal("78.00"),
                "A", new BigDecimal("75.00"), // gap 3.0 -> tie (<= 5)
                "S", new BigDecimal("25.00"),
                "E", new BigDecimal("70.00"), // spread 8.0 -> ambiguity (<= 10)
                "C", new BigDecimal("55.00"));
        Map<String, Integer> l1Counts = Map.of("R", 3, "I", 3, "A", 3, "S", 3, "E", 3, "C", 3);

        var res = engine.evaluate(rules, level2Items, scores, l1Counts, Set.of());

        assertThat(res.recommended()).isTrue();
        // Priority order: RULE_TOP_TIE (20) before RULE_HIGH_AMBIGUITY (30)
        assertThat(res.triggeredRuleCodes()).containsExactly("RULE_TOP_TIE", "RULE_HIGH_AMBIGUITY");
        // Deduplicated: I and A added once each (2 items each) + E (2 items) = 6 unique items
        assertThat(res.assignedItemCodes()).containsExactly(
                "L2-I-1", "L2-I-2", "L2-A-1", "L2-A-2", "L2-E-1", "L2-E-2");
    }

    @Test
    void allSixAtExactTwoOfThreeCapsAtMaxTwelveItems() {
        Map<String, BigDecimal> scores = Map.of(
                "R", new BigDecimal("50.00"),
                "I", new BigDecimal("50.00"),
                "A", new BigDecimal("50.00"),
                "S", new BigDecimal("50.00"),
                "E", new BigDecimal("50.00"),
                "C", new BigDecimal("50.00"));
        Map<String, Integer> l1Counts = Map.of("R", 2, "I", 2, "A", 2, "S", 2, "E", 2, "C", 2);

        var res = engine.evaluate(rules, level2Items, scores, l1Counts, Set.of());

        assertThat(res.recommended()).isTrue();
        assertThat(res.assignedItemCodes()).hasSize(AdaptiveBranchingEngine.MAX_LEVEL_2_ITEMS);
        // Priority 10 added all 12 items, so priority 20 and 30 added zero new items
        assertThat(res.triggeredRuleCodes()).containsExactly("RULE_LOW_COVERAGE");
    }

    @Test
    void alreadyAnsweredLevel1CodesAreExcluded() {
        Map<String, BigDecimal> scores = Map.of(
                "R", new BigDecimal("50.00"),
                "I", new BigDecimal("80.00"),
                "A", new BigDecimal("79.00"),
                "S", new BigDecimal("20.00"),
                "E", new BigDecimal("20.00"),
                "C", new BigDecimal("20.00"));
        Map<String, Integer> l1Counts = Map.of("R", 3, "I", 3, "A", 3, "S", 3, "E", 3, "C", 3);

        var res = engine.evaluate(rules, level2Items, scores, l1Counts, Set.of("L2-I-1"));

        assertThat(res.assignedItemCodes()).doesNotContain("L2-I-1");
        assertThat(res.assignedItemCodes()).containsExactly("L2-I-2", "L2-A-1", "L2-A-2");
    }
}
