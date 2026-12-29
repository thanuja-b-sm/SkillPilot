package com.skillpilot.service.assessment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.entity.assessment.PgAdaptiveRule;
import com.skillpilot.entity.assessment.PgAssessmentItem;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;

/**
 * Pure deterministic adaptive branching evaluator for Phase 3 Level 2 discovery.
 *
 * - Evaluates versioned rules strictly in ascending priority order.
 * - Priority controls RULE EVALUATION ORDER, NOT score weighting.
 * - LOW_COVERAGE_DIMENSION triggers ONLY for dimensions with exactly 2/3 Level 1 answers
 *   (0/3 or 1/3 remain NULL and cannot become score-eligible through Level 2 alone).
 * - Deduplicates target item codes, excludes already-answered Level 1 items, and caps at 12 items.
 */
@Component
@RequiredArgsConstructor
public class AdaptiveBranchingEngine {

    public static final int MAX_LEVEL_2_ITEMS = 12;
    public static final List<String> RIASEC_ORDER = List.of("R", "I", "A", "S", "E", "C");

    private final ObjectMapper objectMapper;

    public record BranchingResult(
            boolean recommended,
            List<String> assignedItemCodes,
            List<String> triggeredRuleCodes,
            List<String> studentFriendlyReasons
    ) {}

    public BranchingResult evaluate(
            List<PgAdaptiveRule> activeRulesOrderedByPriority,
            List<PgAssessmentItem> availableLevel2Items,
            Map<String, BigDecimal> eligibleRiasecScores,
            Map<String, Integer> level1AnsweredCountsByDimension,
            Set<String> alreadyAnsweredLevel1ItemCodes) {

        Map<String, List<String>> level2CodesByDimension = new LinkedHashMap<>();
        for (String dim : RIASEC_ORDER) {
            level2CodesByDimension.put(dim, new ArrayList<>());
        }
        availableLevel2Items.stream()
                .filter(i -> i.getLevel() == AssessmentEnums.AssessmentLevel.LEVEL_2
                        && Boolean.TRUE.equals(i.getIsActive())
                        && i.getConstructDomain() == AssessmentEnums.ConstructDomain.RIASEC)
                .sorted(Comparator.comparingInt(PgAssessmentItem::getDisplayOrder).thenComparing(PgAssessmentItem::getItemCode))
                .forEach(item -> level2CodesByDimension
                        .computeIfAbsent(item.getDimensionCode().toUpperCase(Locale.ROOT), k -> new ArrayList<>())
                        .add(item.getItemCode()));

        List<Map.Entry<String, BigDecimal>> rankedEligible = eligibleRiasecScores.entrySet().stream()
                .filter(e -> e.getValue() != null)
                .sorted(Comparator.<Map.Entry<String, BigDecimal>>comparingDouble(e -> e.getValue().doubleValue()).reversed()
                        .thenComparing(e -> RIASEC_ORDER.indexOf(e.getKey())))
                .toList();

        LinkedHashSet<String> selectedItems = new LinkedHashSet<>();
        List<String> triggeredRules = new ArrayList<>();
        List<String> reasons = new ArrayList<>();

        List<PgAdaptiveRule> sortedRules = activeRulesOrderedByPriority.stream()
                .filter(r -> Boolean.TRUE.equals(r.getIsActive()))
                .sorted(Comparator.comparingInt(PgAdaptiveRule::getPriority).thenComparing(PgAdaptiveRule::getRuleCode))
                .toList();

        for (PgAdaptiveRule rule : sortedRules) {
            JsonNode cond = parseJson(rule.getConditionJson());
            List<String> candidateDims = new ArrayList<>();

            switch (rule.getTriggerType()) {
                case LOW_COVERAGE_DIMENSION -> {
                    int exactL1 = cond.path("exactLevel1Answered").asInt(2);
                    for (String dim : RIASEC_ORDER) {
                        int answered = level1AnsweredCountsByDimension.getOrDefault(dim, 0);
                        // Strictly exact 2/3 — 0/3 and 1/3 remain NULL and are NOT eligible via Level 2 alone
                        if (answered == exactL1) {
                            candidateDims.add(dim);
                        }
                    }
                }
                case TOP_DIMENSION_TIE -> {
                    if (rankedEligible.size() >= 2) {
                        double maxGap = cond.path("maxGapPoints").asDouble(5.0);
                        double gap = rankedEligible.get(0).getValue().doubleValue()
                                - rankedEligible.get(1).getValue().doubleValue();
                        if (gap <= maxGap) {
                            candidateDims.add(rankedEligible.get(0).getKey());
                            candidateDims.add(rankedEligible.get(1).getKey());
                        }
                    }
                }
                case HIGH_AMBIGUITY_SPREAD -> {
                    if (rankedEligible.size() >= 3) {
                        double maxSpread = cond.path("maxTop3SpreadPoints").asDouble(10.0);
                        double spread = rankedEligible.get(0).getValue().doubleValue()
                                - rankedEligible.get(2).getValue().doubleValue();
                        if (spread <= maxSpread) {
                            candidateDims.add(rankedEligible.get(0).getKey());
                            candidateDims.add(rankedEligible.get(1).getKey());
                            candidateDims.add(rankedEligible.get(2).getKey());
                        }
                    }
                }
            }

            boolean addedAnyForRule = false;
            for (String dim : candidateDims) {
                for (String code : level2CodesByDimension.getOrDefault(dim, List.of())) {
                    if (selectedItems.size() >= MAX_LEVEL_2_ITEMS) break;
                    if (alreadyAnsweredLevel1ItemCodes.contains(code)) continue;
                    if (selectedItems.add(code)) {
                        addedAnyForRule = true;
                    }
                }
            }
            if (addedAnyForRule) {
                triggeredRules.add(rule.getRuleCode());
                reasons.add(rule.getDescription());
            }
        }

        // Preserve stable item display order
        Map<String, Integer> orderMap = new HashMap<>();
        for (PgAssessmentItem item : availableLevel2Items) {
            orderMap.put(item.getItemCode(), item.getDisplayOrder());
        }
        List<String> orderedAssigned = selectedItems.stream()
                .sorted(Comparator.comparingInt(c -> orderMap.getOrDefault(c, Integer.MAX_VALUE)))
                .toList();

        return new BranchingResult(!orderedAssigned.isEmpty(), orderedAssigned, triggeredRules, reasons);
    }

    private JsonNode parseJson(String json) {
        try {
            return objectMapper.readTree(json != null && !json.isBlank() ? json : "{}");
        } catch (Exception e) {
            return objectMapper.createObjectNode();
        }
    }
}
