package com.skillpilot.service.guidance;

import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * Phase 5 reproducible benchmarking, sensitivity, agreement, and ranking-evaluation harness.
 *
 * Uses the REAL production CareerSuitabilityEngine and CareerReadinessEngine without
 * mutating database state, schema, or active production configuration (phase4-v1.0).
 *
 * NEVER fabricates empirical labels, expert ratings, or demographic fairness claims.
 */
public final class Phase5BenchmarkHarness {

    private static final ObjectMapper CANONICAL_MAPPER = JsonMapper.builder()
            .configure(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY, true)
            .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true)
            .build();

    private Phase5BenchmarkHarness() {}

    public record RankingMetrics(int requestedK, int effectiveK, boolean truncatedK,
                                 double precisionAtK, double recallAtK, double ndcgAtK) {}

    public record RankShiftReport(
            String configLabel,
            int commonEligibleCount,
            int excludedNullCount,
            List<String> rankedCareerIds,
            int pairwiseRankChangesVsBaseline,
            double spearmanFootruleNormalized,
            double spearmanRho,
            boolean instabilityFlagged
    ) {}

    public record SuitabilityScenario(
            String careerId,
            Map<String, BigDecimal> studentRiasec,
            Map<String, BigDecimal> studentWorkValues,
            String studentMajorFieldOfStudy,
            CareerSuitabilityEngine.CareerRiasecInput careerRiasec,
            Map<String, BigDecimal> careerWorkValues,
            List<CareerSuitabilityEngine.CareerEducationInput> careerEducationProfiles
    ) {}

    public record BenchmarkReportEnvelope(
            String schemaVersion,
            String scenarioCorpusVersion,
            String datasetVersion,
            String suitabilityVersion,
            String readinessVersion,
            String configVersion,
            String evaluationType,
            List<String> scenarioIds,
            String inputSnapshotSha256,
            List<String> parameterVariations,
            String executedAt,
            String resultSha256
    ) {}

    /**
     * Proportional OAT weight rescaling preserving wR + wW + wA = 1.000 exactly.
     *
     * @param component "RIASEC", "WORK_VALUES", or "ACADEMIC"
     */
    public static CareerSuitabilityEngine.SuitabilityConfig rescaleWeights(
            CareerSuitabilityEngine.SuitabilityConfig base,
            String component,
            BigDecimal newWeight
    ) {
        if (newWeight == null || newWeight.compareTo(BigDecimal.ZERO) < 0 || newWeight.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalArgumentException("newWeight must be in [0, 1)");
        }
        BigDecimal wR = base.riasecWeight();
        BigDecimal wW = base.workValuesWeight();
        BigDecimal wA = base.academicWeight();
        BigDecimal remaining = BigDecimal.ONE.subtract(newWeight).setScale(3, RoundingMode.HALF_UP);

        BigDecimal nR, nW, nA;
        switch (component.toUpperCase(Locale.ROOT)) {
            case "RIASEC" -> {
                nR = newWeight.setScale(3, RoundingMode.HALF_UP);
                BigDecimal denom = wW.add(wA);
                nW = denom.signum() == 0 ? remaining.divide(BigDecimal.valueOf(2), 3, RoundingMode.HALF_UP)
                        : remaining.multiply(wW).divide(denom, 3, RoundingMode.HALF_UP);
                nA = BigDecimal.ONE.subtract(nR).subtract(nW).setScale(3, RoundingMode.HALF_UP);
            }
            case "WORK_VALUES" -> {
                nW = newWeight.setScale(3, RoundingMode.HALF_UP);
                BigDecimal denom = wR.add(wA);
                nR = denom.signum() == 0 ? remaining.divide(BigDecimal.valueOf(2), 3, RoundingMode.HALF_UP)
                        : remaining.multiply(wR).divide(denom, 3, RoundingMode.HALF_UP);
                nA = BigDecimal.ONE.subtract(nW).subtract(nR).setScale(3, RoundingMode.HALF_UP);
            }
            case "ACADEMIC" -> {
                nA = newWeight.setScale(3, RoundingMode.HALF_UP);
                BigDecimal denom = wR.add(wW);
                nR = denom.signum() == 0 ? remaining.divide(BigDecimal.valueOf(2), 3, RoundingMode.HALF_UP)
                        : remaining.multiply(wR).divide(denom, 3, RoundingMode.HALF_UP);
                nW = BigDecimal.ONE.subtract(nA).subtract(nR).setScale(3, RoundingMode.HALF_UP);
            }
            default -> throw new IllegalArgumentException("Unknown weight component: " + component);
        }
        return new CareerSuitabilityEngine.SuitabilityConfig(
                nR, nW, nA,
                base.riasecWeightFloor(),
                base.elevationWarningSpreadThreshold(),
                base.academicAliasVersion()
        );
    }

    public static RankingMetrics computeRankingMetrics(
            List<String> rankedCareerIds,
            Map<String, Integer> relevanceLabels,
            int k
    ) {
        if (k <= 0) throw new IllegalArgumentException("k must be positive");
        if (relevanceLabels == null || relevanceLabels.isEmpty()) {
            throw new IllegalArgumentException("Ground-truth relevance labels are required.");
        }
        // Only explicitly labeled careers participate; missing labels are NEVER treated as 0.
        List<String> labeledOrder = rankedCareerIds.stream()
                .filter(relevanceLabels::containsKey)
                .toList();
        int effectiveK = Math.min(k, labeledOrder.size());
        boolean truncated = effectiveK < k;
        if (effectiveK == 0) {
            return new RankingMetrics(k, 0, true, 0.0, 0.0, 0.0);
        }
        int relevantTotal = (int) relevanceLabels.values().stream().filter(v -> v != null && v > 0).count();
        if (relevantTotal == 0) {
            return new RankingMetrics(k, effectiveK, truncated, 0.0, 0.0, 0.0);
        }

        int relevantInTopK = 0;
        double dcg = 0.0;
        for (int i = 0; i < effectiveK; i++) {
            int rel = relevanceLabels.get(labeledOrder.get(i));
            if (rel > 0) relevantInTopK++;
            dcg += (Math.pow(2.0, rel) - 1.0) / (Math.log(i + 2.0) / Math.log(2.0));
        }

        List<Integer> idealRels = relevanceLabels.values().stream()
                .sorted(Comparator.reverseOrder())
                .limit(effectiveK)
                .toList();
        double idcg = 0.0;
        for (int i = 0; i < idealRels.size(); i++) {
            idcg += (Math.pow(2.0, idealRels.get(i)) - 1.0) / (Math.log(i + 2.0) / Math.log(2.0));
        }

        double precision = (double) relevantInTopK / effectiveK;
        double recall = (double) relevantInTopK / relevantTotal;
        double ndcg = idcg > 0.0 ? dcg / idcg : 0.0;
        return new RankingMetrics(k, effectiveK, truncated, round4(precision), round4(recall), round4(ndcg));
    }

    /**
     * Compares two scored maps strictly on their shared non-NULL intersection.
     * Ties use average ranks for Spearman rho and deterministic (score DESC, careerId ASC) ordering.
     */
    public static RankShiftReport compareScoredMaps(
            String configLabel,
            Map<String, BigDecimal> baselineScores,
            Map<String, BigDecimal> variantScores
    ) {
        Set<String> allIds = new LinkedHashSet<>(baselineScores.keySet());
        allIds.addAll(variantScores.keySet());
        List<String> common = allIds.stream()
                .filter(id -> baselineScores.get(id) != null && variantScores.get(id) != null)
                .sorted()
                .toList();
        int excludedNull = allIds.size() - common.size();

        List<String> baseOrder = orderScoresDeterministic(baselineScores, common);
        List<String> varOrder = orderScoresDeterministic(variantScores, common);

        Map<String, Integer> varPos = new HashMap<>();
        for (int i = 0; i < varOrder.size(); i++) varPos.put(varOrder.get(i), i);

        int inversions = 0;
        for (int i = 0; i < baseOrder.size(); i++) {
            for (int j = i + 1; j < baseOrder.size(); j++) {
                if (varPos.get(baseOrder.get(i)) > varPos.get(baseOrder.get(j))) {
                    inversions++;
                }
            }
        }

        double[] baseAvgRanks = averageRanks(baselineScores, common);
        double[] varAvgRanks = averageRanks(variantScores, common);
        double footrule = 0.0;
        for (int i = 0; i < common.size(); i++) {
            footrule += Math.abs(baseAvgRanks[i] - varAvgRanks[i]);
        }
        int n = common.size();
        double maxFootrule = Math.max(1.0, Math.floor((n * n) / 2.0));
        double rho = n >= 2 ? pearson(baseAvgRanks, varAvgRanks) : 1.0;

        int top5Changes = 0;
        int topN = Math.min(5, n);
        Set<String> baseTop = new HashSet<>(baseOrder.subList(0, topN));
        Set<String> varTop = new HashSet<>(varOrder.subList(0, topN));
        for (String id : baseTop) if (!varTop.contains(id)) top5Changes++;

        boolean unstable = rho < 0.80 || top5Changes > 3;
        return new RankShiftReport(configLabel, n, excludedNull, varOrder, inversions,
                round4(footrule / maxFootrule), round4(rho), unstable);
    }

    public static Map<String, BigDecimal> scoreSuitability(
            List<SuitabilityScenario> scenarios,
            CareerSuitabilityEngine.SuitabilityConfig config,
            CareerSuitabilityEngine engine
    ) {
        Map<String, BigDecimal> out = new LinkedHashMap<>();
        for (SuitabilityScenario s : scenarios) {
            var res = engine.evaluate(
                    config, s.studentRiasec(), s.studentWorkValues(),
                    s.studentMajorFieldOfStudy(), s.careerRiasec(),
                    s.careerWorkValues(), s.careerEducationProfiles());
            out.put(s.careerId(), res.score());
        }
        return out;
    }

    public static List<String> orderScoresDeterministic(Map<String, BigDecimal> scores, Collection<String> ids) {
        List<String> list = new ArrayList<>(ids);
        list.sort((a, b) -> {
            BigDecimal sa = scores.get(a);
            BigDecimal sb = scores.get(b);
            if (sa == null && sb == null) return a.compareTo(b);
            if (sa == null) return 1;
            if (sb == null) return -1;
            int cmp = sb.compareTo(sa);
            return cmp != 0 ? cmp : a.compareTo(b);
        });
        return list;
    }

    /**
     * Fleiss' kappa for NOMINAL multi-rater categorical ratings (e.g. occupation mapping classes).
     * Each row is a count vector across categories summing to nRaters (constant across rows).
     */
    public static double computeFleissKappa(int[][] countsPerItemCategory) {
        if (countsPerItemCategory == null || countsPerItemCategory.length == 0) {
            throw new IllegalArgumentException("At least one rated item is required.");
        }
        int numItems = countsPerItemCategory.length;
        int numCats = countsPerItemCategory[0].length;
        if (numCats < 2) throw new IllegalArgumentException("At least two categories are required.");

        int nRaters = Arrays.stream(countsPerItemCategory[0]).sum();
        if (nRaters < 2) throw new IllegalArgumentException("At least two raters are required.");

        double[] pCol = new double[numCats];
        double pBar = 0.0;
        for (int[] row : countsPerItemCategory) {
            int rowSum = Arrays.stream(row).sum();
            if (rowSum != nRaters) {
                throw new IllegalArgumentException("All items must have the same number of raters for Fleiss' kappa.");
            }
            double sumSq = 0.0;
            for (int j = 0; j < numCats; j++) {
                pCol[j] += row[j];
                sumSq += row[j] * (row[j] - 1.0);
            }
            pBar += sumSq / (nRaters * (nRaters - 1.0));
        }
        pBar /= numItems;

        double pExpected = 0.0;
        double totalRatings = (double) numItems * nRaters;
        for (int j = 0; j < numCats; j++) {
            double pj = pCol[j] / totalRatings;
            pExpected += pj * pj;
        }
        double denom = 1.0 - pExpected;
        if (Math.abs(denom) < 1e-12) return pBar >= 1.0 - 1e-12 ? 1.0 : 0.0;
        return round4((pBar - pExpected) / denom);
    }

    /**
     * Quadratic-weighted Cohen's kappa for ORDINAL paired ratings (e.g. relevance 0-2 or proficiency 1-5).
     */
    public static double computeQuadraticWeightedKappa(int[] raterA, int[] raterB, int minVal, int maxVal) {
        if (raterA == null || raterB == null || raterA.length != raterB.length || raterA.length == 0) {
            throw new IllegalArgumentException("Paired non-empty ordinal arrays of equal length are required.");
        }
        int numCats = maxVal - minVal + 1;
        if (numCats < 2) throw new IllegalArgumentException("Ordinal scale must span at least 2 levels.");

        int n = raterA.length;
        double[][] obs = new double[numCats][numCats];
        double[] histA = new double[numCats];
        double[] histB = new double[numCats];
        for (int i = 0; i < n; i++) {
            int a = raterA[i] - minVal;
            int b = raterB[i] - minVal;
            if (a < 0 || a >= numCats || b < 0 || b >= numCats) {
                throw new IllegalArgumentException("Rating out of scale bounds [" + minVal + ", " + maxVal + "].");
            }
            obs[a][b] += 1.0;
            histA[a] += 1.0;
            histB[b] += 1.0;
        }

        double maxDiffSq = Math.pow(numCats - 1.0, 2.0);
        double num = 0.0;
        double den = 0.0;
        for (int i = 0; i < numCats; i++) {
            for (int j = 0; j < numCats; j++) {
                double w = Math.pow(i - j, 2.0) / maxDiffSq;
                num += w * obs[i][j];
                den += w * (histA[i] * histB[j] / n);
            }
        }
        if (Math.abs(den) < 1e-12) return 1.0;
        return round4(1.0 - (num / den));
    }

    public static double computePercentAgreement(boolean[] raterA, boolean[] raterB) {
        if (raterA == null || raterB == null || raterA.length != raterB.length || raterA.length == 0) {
            throw new IllegalArgumentException("Paired non-empty boolean arrays of equal length are required.");
        }
        int agree = 0;
        for (int i = 0; i < raterA.length; i++) if (raterA[i] == raterB[i]) agree++;
        return round4((double) agree / raterA.length);
    }

    /**
     * Krippendorff's alpha (ordinal metric) for multi-rater panels (e.g. 3-5 raters).
     *
     * - Missing ratings must be passed as {@code null} and are NEVER imputed.
     * - Items with fewer than 2 non-null ratings are excluded per Krippendorff's definition.
     * - Returns {@code Double.NaN} when expected disagreement D_e == 0 (undefined denominator,
     *   e.g. every rater assigns the exact same constant value to every item).
     * - Throws {@link IllegalArgumentException} when fewer than 2 pairable items/observations exist
     *   or when any non-null rating lies outside [minVal, maxVal].
     *
     * Note: Two-rater quadratic-weighted Cohen's kappa is NOT a multi-rater statistic; use this
     * method for 3-5 rater ordinal panels (relevance 0-2, proficiency 1-5).
     */
    public static double computeOrdinalKrippendorffAlpha(Integer[][] ratingsByItemRater, int minVal, int maxVal) {
        if (ratingsByItemRater == null || ratingsByItemRater.length == 0) {
            throw new IllegalArgumentException("At least one rated item is required.");
        }
        int numCats = maxVal - minVal + 1;
        if (numCats < 2) {
            throw new IllegalArgumentException("Ordinal scale must span at least 2 levels.");
        }

        double[] marginal = new double[numCats];
        double totalPairable = 0.0;
        double doNumer = 0.0;
        int pairableItems = 0;

        // First pass: validate and compute marginal counts across pairable units (m_u >= 2)
        List<int[]> validRows = new ArrayList<>();
        for (Integer[] row : ratingsByItemRater) {
            if (row == null) continue;
            List<Integer> vals = new ArrayList<>();
            for (Integer raw : row) {
                if (raw == null) continue; // missing observation excluded without imputation
                if (raw < minVal || raw > maxVal) {
                    throw new IllegalArgumentException("Rating " + raw + " out of ordinal bounds [" + minVal + ", " + maxVal + "].");
                }
                vals.add(raw - minVal);
            }
            if (vals.size() >= 2) {
                int[] arr = vals.stream().mapToInt(Integer::intValue).toArray();
                validRows.add(arr);
                pairableItems++;
                totalPairable += arr.length;
                for (int v : arr) marginal[v] += 1.0;
            }
        }

        if (pairableItems == 0 || totalPairable < 2.0) {
            throw new IllegalArgumentException("Insufficient pairable observations for ordinal Krippendorff's alpha.");
        }

        // Precompute Krippendorff ordinal squared difference matrix delta^2(c, k)
        double[][] delta2 = new double[numCats][numCats];
        for (int c = 0; c < numCats; c++) {
            for (int k = c + 1; k < numCats; k++) {
                double midSum = 0.0;
                for (int g = c; g <= k; g++) midSum += marginal[g];
                double d = midSum - (marginal[c] + marginal[k]) / 2.0;
                double d2 = d * d;
                delta2[c][k] = d2;
                delta2[k][c] = d2;
            }
        }

        // Observed disagreement D_o
        for (int[] row : validRows) {
            double m = row.length;
            double pairSum = 0.0;
            for (int i = 0; i < row.length; i++) {
                for (int j = 0; j < row.length; j++) {
                    if (i != j) pairSum += delta2[row[i]][row[j]];
                }
            }
            doNumer += pairSum / (m - 1.0);
        }
        double dO = doNumer / totalPairable;

        // Expected disagreement D_e
        double deNumer = 0.0;
        for (int c = 0; c < numCats; c++) {
            for (int k = 0; k < numCats; k++) {
                if (c != k) deNumer += marginal[c] * marginal[k] * delta2[c][k];
            }
        }
        double dE = deNumer / (totalPairable * (totalPairable - 1.0));
        if (Math.abs(dE) < 1e-12) {
            return Double.NaN; // undefined denominator (zero variance across all ratings)
        }
        return round4(1.0 - (dO / dE));
    }

    /**
     * Builds a deterministic report envelope whose resultSha256 is computed strictly from
     * canonical sorted-key JSON of the benchmark result content, EXCLUDING volatile executedAt.
     */
    public static BenchmarkReportEnvelope buildReportEnvelope(
            String schemaVersion,
            String scenarioCorpusVersion,
            String datasetVersion,
            String suitabilityVersion,
            String readinessVersion,
            String configVersion,
            String evaluationType,
            List<String> scenarioIds,
            String inputSnapshotSha256,
            List<String> parameterVariations,
            String executedAtIsoUtc,
            Map<String, Object> resultPayload
    ) {
        String canonicalJson;
        try {
            Map<String, Object> hashable = new LinkedHashMap<>();
            hashable.put("configVersion", configVersion);
            hashable.put("datasetVersion", datasetVersion);
            hashable.put("evaluationType", evaluationType);
            hashable.put("inputSnapshotSha256", inputSnapshotSha256);
            hashable.put("parameterVariations", parameterVariations);
            hashable.put("readinessVersion", readinessVersion);
            hashable.put("resultPayload", resultPayload);
            hashable.put("scenarioCorpusVersion", scenarioCorpusVersion);
            hashable.put("scenarioIds", scenarioIds);
            hashable.put("schemaVersion", schemaVersion);
            hashable.put("suitabilityVersion", suitabilityVersion);
            canonicalJson = CANONICAL_MAPPER.writeValueAsString(hashable);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize canonical benchmark envelope", e);
        }
        return new BenchmarkReportEnvelope(
                schemaVersion, scenarioCorpusVersion, datasetVersion,
                suitabilityVersion, readinessVersion, configVersion,
                evaluationType, List.copyOf(scenarioIds), inputSnapshotSha256,
                List.copyOf(parameterVariations), executedAtIsoUtc, sha256Hex(canonicalJson)
        );
    }

    public static String sha256Hex(String canonicalPayload) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(canonicalPayload.getBytes(StandardCharsets.UTF_8))).toUpperCase(Locale.ROOT);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static double[] averageRanks(Map<String, BigDecimal> scores, List<String> common) {
        List<String> sorted = orderScoresDeterministic(scores, common);
        Map<String, Double> rankById = new HashMap<>();
        int i = 0;
        while (i < sorted.size()) {
            int j = i;
            BigDecimal val = scores.get(sorted.get(i));
            while (j + 1 < sorted.size() && scores.get(sorted.get(j + 1)).compareTo(val) == 0) {
                j++;
            }
            double avg = (i + j) / 2.0 + 1.0;
            for (int k = i; k <= j; k++) rankById.put(sorted.get(k), avg);
            i = j + 1;
        }
        double[] out = new double[common.size()];
        for (int idx = 0; idx < common.size(); idx++) out[idx] = rankById.get(common.get(idx));
        return out;
    }

    private static double pearson(double[] x, double[] y) {
        int n = x.length;
        double mx = Arrays.stream(x).average().orElse(0.0);
        double my = Arrays.stream(y).average().orElse(0.0);
        double num = 0.0, dx2 = 0.0, dy2 = 0.0;
        for (int i = 0; i < n; i++) {
            double dx = x[i] - mx;
            double dy = y[i] - my;
            num += dx * dy;
            dx2 += dx * dx;
            dy2 += dy * dy;
        }
        double den = Math.sqrt(dx2 * dy2);
        return den < 1e-12 ? 1.0 : num / den;
    }

    private static double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }
}
