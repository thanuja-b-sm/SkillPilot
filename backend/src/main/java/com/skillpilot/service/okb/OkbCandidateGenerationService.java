package com.skillpilot.service.okb;

import com.skillpilot.entity.Career;
import com.skillpilot.entity.okb.OkbSourceOccupation;
import lombok.Builder;
import lombok.Data;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Phase 2 Stage D.3: Deterministic, explainable ICT occupational candidate generator.
 *
 * - Two-tier taxonomy retrieval:
 *     PRIMARY_ICT       : ESCO ISCO 25*, 35*, 133*; O*NET 15-xxxx (excluding residual catch-alls).
 *     EXTENDED_ADJACENT : ESCO ISCO 2166, 2120, 2421 (separately labeled; never auto-classified as ICT).
 * - Word-boundary normalized tokenization (eliminates short-token substring false positives
 *   such as "ui" matching "telecommunications manager").
 * - Ranking score is an uncalibrated candidate-ordering signal ONLY — NEVER a probability
 *   or automatic approval.
 */
@Service
public class OkbCandidateGenerationService {

    public static final Set<String> PRIMARY_ESCO_ISCO_PREFIXES = Set.of("25", "35", "133");
    public static final Set<String> EXTENDED_ESCO_ISCO_PREFIXES = Set.of("2166", "2120", "2421");
    public static final Set<String> EXCLUDED_ONET_RESIDUALS = Set.of("15-1299.00", "15-2099.00");

    private static final Set<String> STOPWORDS = Set.of(
            "and", "or", "the", "of", "for", "in", "to", "a", "an", "with", "on", "at", "by", "all", "other");

    // Centrally documented, uncalibrated ranking weights (for human-review ordering ONLY)
    private static final double WEIGHT_EXACT_LABEL = 0.50;
    private static final double WEIGHT_TOKEN_OVERLAP = 0.35;
    private static final double WEIGHT_DESC_OVERLAP = 0.15;

    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");

    public enum ScopeTier {
        PRIMARY_ICT,
        EXTENDED_ADJACENT,
        OUT_OF_SCOPE
    }

    @Data
    @Builder
    public static class CandidateEvidence {
        private String canonicalMappingKey;
        private String careerId;
        private String careerTitle;
        private String sourceOccId;
        private String provider;
        private String externalId;
        private String preferredLabel;
        private String classificationCode;
        private ScopeTier scopeTier;
        private boolean exactNormalizedLabelMatch;
        private double tokenOverlapScore;
        private double descriptionOverlapScore;
        private double uncalibratedRankingSignal;
        private Set<String> matchedTokens;
        private List<String> inclusionReasons;
        private List<String> ambiguityNotes;
    }

    public List<CandidateEvidence> generateCandidates(
            Career career,
            String provider,
            Collection<OkbSourceOccupation> sourceOccupations,
            boolean includeExtendedScope,
            int maxResults) {

        String normCareerTitle = normalize(career.getTitle());
        Set<String> careerTitleTokens = tokenize(career.getTitle());
        // Include typical roles as additional query tokens (never short single chars)
        Set<String> queryTokens = new LinkedHashSet<>(careerTitleTokens);
        if (career.getTypicalRoles() != null) {
            for (String role : career.getTypicalRoles()) {
                queryTokens.addAll(tokenize(role));
            }
        }
        Set<String> careerDescTokens = tokenize(career.getDescription());

        List<CandidateEvidence> results = new ArrayList<>();
        for (OkbSourceOccupation occ : sourceOccupations) {
            ScopeTier tier = classifyScopeTier(provider, occ.getClassificationCode());
            if (tier == ScopeTier.OUT_OF_SCOPE) continue;
            if (tier == ScopeTier.EXTENDED_ADJACENT && !includeExtendedScope) continue;

            String normLabel = normalize(occ.getPreferredLabel());
            boolean exactMatch = !normCareerTitle.isEmpty() && normCareerTitle.equals(normLabel);

            Set<String> occTokens = tokenize(occ.getPreferredLabel());
            Set<String> altTokens = tokenize(occ.getAltLabelsJson());
            Set<String> allOccTitleTokens = new LinkedHashSet<>(occTokens);
            allOccTitleTokens.addAll(altTokens);

            Set<String> matchedTokens = new LinkedHashSet<>(queryTokens);
            matchedTokens.retainAll(allOccTitleTokens);

            double tokenOverlap = jaccard(careerTitleTokens, occTokens);
            if (!altTokens.isEmpty()) {
                tokenOverlap = Math.max(tokenOverlap, jaccard(queryTokens, allOccTitleTokens));
            }
            double descOverlap = jaccard(careerDescTokens, tokenize(occ.getDescription()));

            // Require either exact normalized label match OR at least one meaningful whole-token match
            if (!exactMatch && matchedTokens.isEmpty()) continue;

            double signal = (exactMatch ? WEIGHT_EXACT_LABEL : 0.0)
                    + (WEIGHT_TOKEN_OVERLAP * tokenOverlap)
                    + (WEIGHT_DESC_OVERLAP * descOverlap);

            List<String> reasons = new ArrayList<>();
            if (exactMatch) reasons.add("Exact normalized preferred label match");
            if (!matchedTokens.isEmpty()) reasons.add("Whole-token overlap: " + matchedTokens);
            if (tier == ScopeTier.EXTENDED_ADJACENT) reasons.add("Retrieved from EXTENDED_ADJACENT scope (requires explicit ICT relevance review)");

            List<String> notes = new ArrayList<>();
            notes.add("Candidate signal is uncalibrated ordering evidence only; human review required before approval.");
            if (descOverlap == 0.0) notes.add("Zero lexical description overlap; verify occupational scope manually.");

            results.add(CandidateEvidence.builder()
                    .canonicalMappingKey(OkbMappingKey.forOccupation(career.getId(), provider, occ.getExternalId()))
                    .careerId(career.getId())
                    .careerTitle(career.getTitle())
                    .sourceOccId(occ.getId())
                    .provider(provider.toUpperCase(Locale.ROOT))
                    .externalId(occ.getExternalId())
                    .preferredLabel(occ.getPreferredLabel())
                    .classificationCode(occ.getClassificationCode())
                    .scopeTier(tier)
                    .exactNormalizedLabelMatch(exactMatch)
                    .tokenOverlapScore(round4(tokenOverlap))
                    .descriptionOverlapScore(round4(descOverlap))
                    .uncalibratedRankingSignal(round4(signal))
                    .matchedTokens(matchedTokens)
                    .inclusionReasons(reasons)
                    .ambiguityNotes(notes)
                    .build());
        }

        // Deterministic sort: highest signal, primary tier first, then external_id ascending
        results.sort(Comparator
                .comparingDouble(CandidateEvidence::getUncalibratedRankingSignal).reversed()
                .thenComparing(c -> c.getScopeTier() == ScopeTier.PRIMARY_ICT ? 0 : 1)
                .thenComparing(CandidateEvidence::getExternalId));

        return results.size() > maxResults ? results.subList(0, maxResults) : results;
    }

    public static ScopeTier classifyScopeTier(String provider, String classificationCode) {
        if (classificationCode == null || classificationCode.isBlank()) {
            return ScopeTier.OUT_OF_SCOPE;
        }
        String code = classificationCode.trim();
        if ("ONET".equalsIgnoreCase(provider)) {
            if (EXCLUDED_ONET_RESIDUALS.contains(code)) return ScopeTier.OUT_OF_SCOPE;
            return code.startsWith("15-") ? ScopeTier.PRIMARY_ICT : ScopeTier.OUT_OF_SCOPE;
        }
        if ("ESCO".equalsIgnoreCase(provider)) {
            for (String p : PRIMARY_ESCO_ISCO_PREFIXES) {
                if (code.startsWith(p)) return ScopeTier.PRIMARY_ICT;
            }
            for (String p : EXTENDED_ESCO_ISCO_PREFIXES) {
                if (code.startsWith(p)) return ScopeTier.EXTENDED_ADJACENT;
            }
        }
        return ScopeTier.OUT_OF_SCOPE;
    }

    static String normalize(String input) {
        if (input == null) return "";
        String nfkc = Normalizer.normalize(input, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        return NON_ALNUM.matcher(nfkc).replaceAll(" ").trim();
    }

    static Set<String> tokenize(String input) {
        String norm = normalize(input);
        if (norm.isEmpty()) return Set.of();
        Set<String> tokens = new LinkedHashSet<>();
        for (String tok : norm.split("\\s+")) {
            // Keep tokens length >= 2 (word-boundary exact tokens, never substring matching!)
            if (tok.length() >= 2 && !STOPWORDS.contains(tok)) {
                tokens.add(tok);
            }
        }
        return tokens;
    }

    private static double jaccard(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        Set<String> inter = new HashSet<>(a);
        inter.retainAll(b);
        Set<String> union = new HashSet<>(a);
        union.addAll(b);
        return union.isEmpty() ? 0.0 : (double) inter.size() / union.size();
    }

    private static double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }
}
