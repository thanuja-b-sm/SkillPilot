package com.skillpilot.service.matching;

import com.skillpilot.entity.Career;
import com.skillpilot.entity.CareerPreference;
import lombok.Builder;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Evaluates interest alignment based on domain interests and career direction preferences.
 *
 * Honors Career Intent:
 * - NOT_FOR_ME / DISMISSED -> explicitly marks isExcluded = true.
 * - TARGET -> strong positive direction signal without forcing rank 1.
 * - INTERESTED -> 100.0 preference signal.
 * - MAYBE -> 60.0 preference signal.
 */
@Component
public class InterestAlignmentCalculator {

    @Getter
    @Builder
    public static class InterestEvaluation {
        private final double score;             // 0.0 - 100.0
        private final boolean hasEvidence;
        private final boolean isExcluded;
        private final String preference;
        private final String explanation;
    }

    public InterestEvaluation evaluate(
            Career career,
            Set<String> userInterestDomains,
            CareerPreference preference
    ) {
        boolean hasPref = preference != null;
        boolean hasDomains = userInterestDomains != null && !userInterestDomains.isEmpty();

        if (!hasPref && !hasDomains) {
            return InterestEvaluation.builder()
                    .score(0.0)
                    .hasEvidence(false)
                    .isExcluded(false)
                    .preference(null)
                    .explanation("No domain interests or career direction preferences provided.")
                    .build();
        }

        boolean isExcluded = preference != null && preference.isExcluded();
        String prefString = preference != null ? preference.name() : null;

        if (isExcluded) {
            return InterestEvaluation.builder()
                    .score(0.0)
                    .hasEvidence(true)
                    .isExcluded(true)
                    .preference(prefString)
                    .explanation("Excluded from recommended directions based on your preference (Not For Me).")
                    .build();
        }

        double prefScore;
        String prefLabel;
        if (preference == CareerPreference.INTERESTED) {
            prefScore = 100.0;
            prefLabel = "Marked 'Interested' in career directions";
        } else if (preference == CareerPreference.MAYBE) {
            prefScore = 60.0;
            prefLabel = "Marked 'Maybe' in career directions";
        } else {
            prefScore = 50.0;
            prefLabel = "Neutral direction preference";
        }

        double domainScore = 0.0;
        boolean matchedDomain = false;
        if (hasDomains) {
            String careerCat = career.getCategory() != null ? career.getCategory().toLowerCase() : "";
            String careerTitle = career.getTitle() != null ? career.getTitle().toLowerCase() : "";

            matchedDomain = userInterestDomains.stream().anyMatch(domain -> {
                if (domain == null) return false;
                String dLower = domain.toLowerCase();
                return careerCat.contains(dLower) || dLower.contains(careerCat)
                        || careerTitle.contains(dLower) || dLower.contains(careerTitle);
            });

            domainScore = matchedDomain ? 100.0 : 30.0;
        }

        double combinedScore;
        String explanation;
        if (hasPref && hasDomains) {
            combinedScore = (prefScore * 0.60) + (domainScore * 0.40);
            explanation = prefLabel + (matchedDomain
                    ? "; aligns with your selected interest domain (" + career.getCategory() + ")."
                    : "; outside your selected primary interest domains.");
        } else if (hasPref) {
            combinedScore = prefScore;
            explanation = prefLabel + ".";
        } else {
            combinedScore = domainScore;
            explanation = matchedDomain
                    ? "Category matches your selected interest domain (" + career.getCategory() + ")."
                    : "This career category was not selected in your interest discovery.";
        }

        return InterestEvaluation.builder()
                .score(roundOneDecimal(combinedScore))
                .hasEvidence(true)
                .isExcluded(false)
                .preference(prefString)
                .explanation(explanation)
                .build();
    }

    private static double roundOneDecimal(double val) {
        return Math.round(val * 10.0) / 10.0;
    }
}
