package com.skillpilot.service;

import com.skillpilot.dto.response.*;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.CareerSkillRequirement;
import com.skillpilot.entity.EvidenceConfidence;
import com.skillpilot.entity.EvidenceSource;
import com.skillpilot.entity.Skill;
import com.skillpilot.entity.SkillPrerequisite;
import com.skillpilot.entity.User;
import com.skillpilot.repository.SkillPrerequisiteRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Deterministic Skill Gap v4.5 & Deep Diagnostics Engine.
 *
 * AUTHORITATIVE PRINCIPLES:
 * 1. BACKEND OWNS SKILL GAP TRUTH:
 *    Readiness, gap magnitude, priority, evidence coverage, category diagnostics,
 *    and Focus First are computed strictly on the backend.
 *
 * 2. UNKNOWN IS NOT ZERO:
 *    currentLevel = null -> UNASSESSED (gap = null, not required - 0)
 *    currentLevel = 0    -> ASSESSED / EXPLICIT ZERO (gap = required - 0)
 *    currentLevel > 0    -> ASSESSED (gap = max(required - current, 0))
 *
 * 3. CAREER FIT IS NOT SKILL READINESS:
 *    Readiness strictly measures requirement attainment against the target career.
 *    Career recommendation scores/fit remain completely decoupled.
 *
 * 4. OVER-TARGET ATTAINMENT IS CAPPED:
 *    If currentLevel >= requiredLevel, attainment = 1.0 and gap = 0.
 *
 * 5. ESSENTIALITY-AWARE PRIORITIZATION:
 *    Missing/weak essential skills outrank larger supporting gaps.
 *
 * 6. RELATIONAL PREREQUISITE AWARENESS:
 *    Prerequisites that block downstream career requirements receive elevated priority.
 */
@Component
public class SkillGapAnalysisEngine {

    public static final String ALGORITHM_VERSION = "Skill Gap v4.5";

    /** Pure value object decoupling gap diagnostics from any legacy persistence entity. */
    public record SkillLevelInput(
            String skillId,
            String skillName,
            Integer level,
            EvidenceSource source,
            EvidenceConfidence confidence,
            LocalDateTime updatedAt
    ) {
        public SkillLevelInput(String skillId, String skillName, Integer level) {
            this(skillId, skillName, level, EvidenceSource.SELF_ASSESSMENT, EvidenceConfidence.MEDIUM, null);
        }
    }

    private final CareerMapper careerMapper;
    private final SkillPrerequisiteRepository prerequisiteRepository;

    @Autowired
    public SkillGapAnalysisEngine(CareerMapper careerMapper, SkillPrerequisiteRepository prerequisiteRepository) {
        this.careerMapper = careerMapper;
        this.prerequisiteRepository = prerequisiteRepository;
    }

    public SkillGapAnalysisEngine(CareerMapper careerMapper) {
        this(careerMapper, null);
    }

    public SkillGapAnalysisResponse analyze(Career career, Map<String, Integer> userSkillMap) {
        return analyze(career, userSkillMap, null);
    }

    public SkillGapAnalysisResponse analyze(Career career, Map<String, Integer> userSkillMap, User user) {
        List<SkillLevelInput> syntheticUserSkills = new ArrayList<>();
        if (userSkillMap != null) {
            for (Map.Entry<String, Integer> entry : userSkillMap.entrySet()) {
                syntheticUserSkills.add(new SkillLevelInput(entry.getKey(), entry.getKey(), entry.getValue()));
            }
        }
        return analyze(career, syntheticUserSkills, user);
    }

    public SkillGapAnalysisResponse analyze(Career career, List<SkillLevelInput> userSkills) {
        return analyze(career, userSkills, null);
    }

    /**
     * Primary Authoritative Entry Point for Skill Gap analysis (backed by Phase 3 evidence).
     */
    public SkillGapAnalysisResponse analyze(Career career, List<SkillLevelInput> userSkills, User user) {
        CareerResponse careerResponse = careerMapper != null ? careerMapper.toCareerResponse(career) : null;
        List<CareerSkillRequirement> requirements = career != null ? career.getRequiredSkills() : null;

        if (requirements == null || requirements.isEmpty()) {
            GapAnalysisSummaryResponse emptySummary = GapAnalysisSummaryResponse.builder()
                    .readinessScore(0)
                    .demonstratedReadinessScore(0)
                    .overallReadinessScore(0)
                    .evidenceCoverage(0)
                    .assessedRequirements(0)
                    .totalRequirements(0)
                    .unassessedRequirements(0)
                    .atBenchmark(0)
                    .priorityGapCount(0)
                    .significantGapCount(0)
                    .developingCount(0)
                    .build();

            return SkillGapAnalysisResponse.builder()
                    .career(careerResponse)
                    .readinessScore(0)
                    .evidenceCoverage(0)
                    .algorithmVersion(ALGORITHM_VERSION)
                    .summary(emptySummary)
                    .priorities(Collections.emptyList())
                    .requirements(Collections.emptyList())
                    .focusFirst(Collections.emptyList())
                    .categoryDiagnostics(Collections.emptyList())
                    .skillReadiness(0)
                    .experienceAlignment(null)
                    .educationAlignment(null)
                    .overallReadiness(0)
                    .skills(Collections.emptyList())
                    .strengths(Collections.emptyList())
                    .missingSkills(Collections.emptyList())
                    .totalRequiredSkills(0)
                    .completedSkills(0)
                    .build();
        }

        // Map user skills by skill ID
        Map<String, SkillLevelInput> userSkillMap = new HashMap<>();
        if (userSkills != null) {
            for (SkillLevelInput us : userSkills) {
                if (us != null && us.skillId() != null) {
                    userSkillMap.merge(us.skillId(), us, (existing, replacement) -> {
                        int exLevel = existing.level() != null ? existing.level() : -1;
                        int repLevel = replacement.level() != null ? replacement.level() : -1;
                        return repLevel >= exLevel ? replacement : existing;
                    });
                }
            }
        }

        // Load active prerequisites for relational dependency resolution
        List<SkillPrerequisite> activePrereqs = Collections.emptyList();
        if (prerequisiteRepository != null) {
            try {
                activePrereqs = prerequisiteRepository.findByIsActiveTrueOrderByPriorityOrderAsc();
            } catch (Exception ignored) {
                // Standalone test or repository unavailable
            }
        }

        // Build prerequisite lookup maps
        // skillId -> set of prerequisite skillIds
        Map<String, Set<String>> prereqMap = new HashMap<>();
        // prerequisiteSkillId -> set of dependent skillIds
        Map<String, Set<String>> downstreamMap = new HashMap<>();
        for (SkillPrerequisite sp : activePrereqs) {
            if (sp.getSkill() != null && sp.getPrerequisiteSkill() != null) {
                String targetId = sp.getSkill().getId();
                String prereqId = sp.getPrerequisiteSkill().getId();
                prereqMap.computeIfAbsent(targetId, k -> new LinkedHashSet<>()).add(prereqId);
                downstreamMap.computeIfAbsent(prereqId, k -> new LinkedHashSet<>()).add(targetId);
            }
        }

        // Set of all required skill IDs for this target career
        Map<String, CareerSkillRequirement> careerReqMap = new LinkedHashMap<>();
        for (CareerSkillRequirement req : requirements) {
            if (req != null && req.getSkill() != null && req.getSkill().getId() != null) {
                careerReqMap.putIfAbsent(req.getSkill().getId(), req);
            }
        }

        String careerTitle = career != null && career.getTitle() != null ? career.getTitle() : "Target Career";

        List<SkillRequirementGapResponse> requirementResponses = new ArrayList<>();
        List<SkillGapItemResponse> legacyItems = new ArrayList<>();
        List<SkillGapItemResponse> legacyMissing = new ArrayList<>();
        List<String> legacyStrengths = new ArrayList<>();

        double totalOverallWeight = 0.0;
        double fulfilledOverallAttainment = 0.0;
        double totalAssessedWeight = 0.0;
        double fulfilledAssessedAttainment = 0.0;

        int assessedCount = 0;
        int atBenchmarkCount = 0;
        int significantGapCount = 0;
        int developingCount = 0;

        // First pass: basic level, gap, and attainment calculation
        for (CareerSkillRequirement req : careerReqMap.values()) {
            String skillId = req.getSkill().getId();
            String skillName = req.getSkill().getName();
            String categoryName = req.getSkill().getCategoryName() != null
                    ? req.getSkill().getCategoryName()
                    : (req.getSkill().getCategory() != null ? req.getSkill().getCategory() : "General");

            int requiredLevel = clamp(req.getRequiredLevel() == null ? 1 : req.getRequiredLevel(), 1, 5);
            boolean isEssential = Boolean.TRUE.equals(req.getIsEssential());
            double weight = isEssential ? 2.0 : 1.0;

            SkillLevelInput userSkill = userSkillMap.get(skillId);
            boolean isAssessed = userSkill != null && userSkill.level() != null;
            Integer currentLevel = isAssessed ? clamp(userSkill.level(), 0, 5) : null;

            totalOverallWeight += weight;

            Integer gap;
            Double gapPercentage;
            String status;

            if (currentLevel == null) {
                // UNASSESSED: unknown is NOT zero
                gap = null;
                gapPercentage = null;
                status = "UNASSESSED";
            } else {
                assessedCount++;
                totalAssessedWeight += weight;
                double attainment = Math.min(1.0, (double) currentLevel / requiredLevel);
                fulfilledOverallAttainment += attainment * weight;
                fulfilledAssessedAttainment += attainment * weight;

                gap = Math.max(0, requiredLevel - currentLevel);
                gapPercentage = Math.round(((double) gap / requiredLevel) * 1000.0) / 10.0;

                if (gap == 0) {
                    status = "AT_BENCHMARK";
                    atBenchmarkCount++;
                } else if (currentLevel == 0 || gap >= 2) {
                    status = "SIGNIFICANT_GAP";
                    significantGapCount++;
                } else {
                    status = "DEVELOPING";
                    developingCount++;
                }
            }

            // Evidence metadata from UserSkill
            String evidenceSource = null;
            String evidenceConfidence = null;
            LocalDateTime lastUpdated = null;
            String evidenceState;

            if (currentLevel == null) {
                evidenceState = "UNASSESSED";
            } else {
                if (currentLevel == 0) {
                    evidenceState = "ASSESSED_LEVEL_0";
                } else {
                    evidenceState = "ASSESSED_LEVEL_" + currentLevel;
                }
                if (userSkill != null) {
                    evidenceSource = userSkill.source() != null ? userSkill.source().name() : "SELF_ASSESSMENT";
                    evidenceConfidence = userSkill.confidence() != null ? userSkill.confidence().name() : "MEDIUM";
                    lastUpdated = userSkill.updatedAt();
                }
            }

            // Readiness impact
            String readinessImpact;
            if ("AT_BENCHMARK".equals(status)) {
                readinessImpact = "NONE";
            } else if ("UNASSESSED".equals(status)) {
                readinessImpact = isEssential ? "HIGH_POTENTIAL" : "MODERATE_POTENTIAL";
            } else if (isEssential) {
                readinessImpact = "SIGNIFICANT_GAP".equals(status) ? "CRITICAL" : "HIGH";
            } else {
                readinessImpact = "SIGNIFICANT_GAP".equals(status) ? "MODERATE" : "LOW";
            }

            String whyItMatters = isEssential
                    ? "Essential requirement for " + careerTitle + "."
                    : "Supporting skill for " + careerTitle + ".";

            SkillRequirementGapResponse reqDto = SkillRequirementGapResponse.builder()
                    .skillId(skillId)
                    .skillName(skillName)
                    .categoryName(categoryName)
                    .currentLevel(currentLevel)
                    .requiredLevel(requiredLevel)
                    .gap(gap)
                    .gapPercentage(gapPercentage)
                    .status(status)
                    .isEssential(isEssential)
                    .evidenceState(evidenceState)
                    .evidenceSource(evidenceSource)
                    .evidenceConfidence(evidenceConfidence)
                    .lastUpdated(lastUpdated)
                    .whyItMatters(whyItMatters)
                    .readinessImpact(readinessImpact)
                    .build();

            requirementResponses.add(reqDto);
        }

        // Second pass: dependency resolution across career requirements
        Map<String, SkillRequirementGapResponse> respById = requirementResponses.stream()
                .collect(Collectors.toMap(SkillRequirementGapResponse::getSkillId, r -> r));

        for (SkillRequirementGapResponse item : requirementResponses) {
            String skillId = item.getSkillId();
            boolean hasActiveGap = !"AT_BENCHMARK".equals(item.getStatus());

            // 1. Check if this skill blocks any downstream requirements in this career
            List<String> unblockedSkillNames = new ArrayList<>();
            Set<String> downstreamIds = downstreamMap.getOrDefault(skillId, Collections.emptySet());
            for (String downId : downstreamIds) {
                SkillRequirementGapResponse downReq = respById.get(downId);
                if (downReq != null && !"AT_BENCHMARK".equals(downReq.getStatus())) {
                    unblockedSkillNames.add(downReq.getSkillName());
                }
            }
            unblockedSkillNames.sort(String::compareToIgnoreCase);
            item.setUnblockedSkills(unblockedSkillNames);

            // 2. Check if this skill is blocked by any prerequisites in this career
            List<String> missingPrereqNames = new ArrayList<>();
            Set<String> prereqIds = prereqMap.getOrDefault(skillId, Collections.emptySet());
            for (String pId : prereqIds) {
                SkillRequirementGapResponse prereqReq = respById.get(pId);
                if (prereqReq != null && !"AT_BENCHMARK".equals(prereqReq.getStatus())) {
                    missingPrereqNames.add(prereqReq.getSkillName());
                }
            }
            missingPrereqNames.sort(String::compareToIgnoreCase);
            item.setMissingPrerequisites(missingPrereqNames);

            // Determine dependency status
            String depStatus;
            if (hasActiveGap && !unblockedSkillNames.isEmpty()) {
                depStatus = "BLOCKS_OTHER_REQUIREMENTS";
            } else if (hasActiveGap && !missingPrereqNames.isEmpty()) {
                depStatus = "BLOCKED_BY_PREREQUISITES";
            } else {
                depStatus = "INDEPENDENT";
            }
            item.setDependencyStatus(depStatus);

            // Priority determination (considering essentiality, gap size, status, and dependency impact)
            String priority = determinePriority(item.getIsEssential(), item.getGap(), item.getCurrentLevel(), item.getStatus(), depStatus);
            item.setPriority(priority);

            // Detailed priority reason
            item.setPriorityReason(buildPriorityReason(item));

            // Next action
            item.setNextAction(determineNextAction(item));

            // Build legacy item for backward compatibility (e.g. RoadmapGenerationEngine)
            SkillGapItemResponse legacyItem = SkillGapItemResponse.builder()
                    .skillId(skillId)
                    .skillName(item.getSkillName())
                    .category(item.getCategoryName())
                    .currentLevel(item.getCurrentLevel())
                    .requiredLevel(item.getRequiredLevel())
                    .gapAmount(item.getGap() != null ? item.getGap() : 0)
                    .severity(priority.toLowerCase())
                    .isEssential(item.getIsEssential())
                    .recommendedAction(item.getNextAction())
                    .build();

            legacyItems.add(legacyItem);

            if ("AT_BENCHMARK".equals(item.getStatus())) {
                legacyStrengths.add(item.getSkillName() + " (" + (item.getCurrentLevel() != null ? item.getCurrentLevel() : 0) + "/" + item.getRequiredLevel() + ")");
            } else {
                legacyMissing.add(legacyItem);
            }
        }

        // Count priority gaps (CRITICAL or HIGH non-benchmark items)
        int priorityGapCount = (int) requirementResponses.stream()
                .filter(r -> !"AT_BENCHMARK".equals(r.getStatus()) && ("CRITICAL".equals(r.getPriority()) || "HIGH".equals(r.getPriority())))
                .count();

        // Calculate scores
        int overallReadinessScore = totalOverallWeight == 0 ? 0 : clamp((int) Math.round((fulfilledOverallAttainment / totalOverallWeight) * 100.0), 0, 100);
        int demonstratedReadinessScore = totalAssessedWeight == 0 ? 0 : clamp((int) Math.round((fulfilledAssessedAttainment / totalAssessedWeight) * 100.0), 0, 100);
        int evidenceCoverage = requirementResponses.isEmpty() ? 0 : clamp((int) Math.round(((double) assessedCount / requirementResponses.size()) * 100.0), 0, 100);

        // Sort requirements for clean display: category name, priority rank desc, skill name asc
        requirementResponses.sort((a, b) -> {
            int catCmp = a.getCategoryName().compareToIgnoreCase(b.getCategoryName());
            if (catCmp != 0) return catCmp;
            int prioCmp = Integer.compare(priorityRank(b.getPriority()), priorityRank(a.getPriority()));
            if (prioCmp != 0) return prioCmp;
            return a.getSkillName().compareToIgnoreCase(b.getSkillName());
        });

        // Top priorities (filtered for CRITICAL / HIGH non-benchmark items)
        List<SkillRequirementGapResponse> priorities = requirementResponses.stream()
                .filter(r -> !"AT_BENCHMARK".equals(r.getStatus()) && ("CRITICAL".equals(r.getPriority()) || "HIGH".equals(r.getPriority())))
                .sorted(this::compareFocusOrder)
                .toList();

        // Legacy missing sort
        legacyMissing.sort((a, b) -> {
            int s = Integer.compare(priorityRank(a.getSeverity()), priorityRank(b.getSeverity()));
            if (s != 0) return -s;
            int e = Boolean.compare(Boolean.TRUE.equals(b.getIsEssential()), Boolean.TRUE.equals(a.getIsEssential()));
            if (e != 0) return e;
            return Integer.compare(b.getGapAmount(), a.getGapAmount());
        });

        // Generate Focus First diagnostics (top 3 to 5 non-benchmark items)
        List<FocusFirstItemResponse> focusFirst = generateFocusFirst(requirementResponses);

        // Generate Category Diagnostics
        List<CategoryDiagnosticResponse> categoryDiagnostics = generateCategoryDiagnostics(requirementResponses);

        GapAnalysisSummaryResponse summary = GapAnalysisSummaryResponse.builder()
                .readinessScore(overallReadinessScore)
                .demonstratedReadinessScore(demonstratedReadinessScore)
                .overallReadinessScore(overallReadinessScore)
                .evidenceCoverage(evidenceCoverage)
                .assessedRequirements(assessedCount)
                .totalRequirements(requirementResponses.size())
                .unassessedRequirements(requirementResponses.size() - assessedCount)
                .atBenchmark(atBenchmarkCount)
                .priorityGapCount(priorityGapCount)
                .significantGapCount(significantGapCount)
                .developingCount(developingCount)
                .build();

        return SkillGapAnalysisResponse.builder()
                .career(careerResponse)
                .readinessScore(overallReadinessScore)
                .evidenceCoverage(evidenceCoverage)
                .algorithmVersion(ALGORITHM_VERSION)
                .summary(summary)
                .priorities(priorities)
                .requirements(requirementResponses)
                .focusFirst(focusFirst)
                .categoryDiagnostics(categoryDiagnostics)
                .skillReadiness(overallReadinessScore)
                .experienceAlignment(null)
                .educationAlignment(null)
                .overallReadiness(overallReadinessScore)
                .skills(legacyItems)
                .strengths(legacyStrengths.subList(0, Math.min(5, legacyStrengths.size())))
                .missingSkills(legacyMissing)
                .totalRequiredSkills(requirementResponses.size())
                .completedSkills(atBenchmarkCount)
                .build();
    }

    private String determinePriority(boolean isEssential, Integer gap, Integer currentLevel, String status, String dependencyStatus) {
        if ("AT_BENCHMARK".equals(status)) {
            return "LOW";
        }

        // Dependency bonus: a skill blocking downstream requirements gets elevated priority
        boolean blocksOthers = "BLOCKS_OTHER_REQUIREMENTS".equals(dependencyStatus);

        if ("UNASSESSED".equals(status)) {
            if (isEssential) {
                return "CRITICAL";
            }
            return blocksOthers ? "HIGH" : "MEDIUM";
        }

        int gapVal = gap != null ? gap : 0;

        if (isEssential) {
            if (gapVal >= 2 || currentLevel == 0 || blocksOthers) {
                return "CRITICAL";
            }
            if (gapVal == 1) {
                return "HIGH";
            }
            return "MEDIUM";
        } else {
            // Supporting skill
            if (blocksOthers && gapVal >= 2) {
                return "HIGH";
            }
            if (gapVal >= 3) {
                return "HIGH";
            }
            if (gapVal == 2 || blocksOthers) {
                return "MEDIUM";
            }
            return "LOW";
        }
    }

    private String buildPriorityReason(SkillRequirementGapResponse item) {
        if ("AT_BENCHMARK".equals(item.getStatus())) {
            return "Proficiency meets or exceeds career benchmark level.";
        }

        StringBuilder sb = new StringBuilder();
        if (Boolean.TRUE.equals(item.getIsEssential())) {
            sb.append("Essential career requirement");
        } else {
            sb.append("Supporting career skill");
        }

        if ("UNASSESSED".equals(item.getStatus())) {
            sb.append(" with no assessment evidence on record.");
        } else if (item.getCurrentLevel() != null && item.getCurrentLevel() == 0) {
            sb.append(" with explicit baseline proficiency at Level 0 (gap of ").append(item.getGap()).append(").");
        } else {
            sb.append(" with a ").append(item.getGap()).append("-level proficiency gap.");
        }

        if ("BLOCKS_OTHER_REQUIREMENTS".equals(item.getDependencyStatus()) && !item.getUnblockedSkills().isEmpty()) {
            sb.append(" Elevated priority: unblocks downstream requirement(s): ")
              .append(String.join(", ", item.getUnblockedSkills()))
              .append(".");
        } else if ("BLOCKED_BY_PREREQUISITES".equals(item.getDependencyStatus()) && !item.getMissingPrerequisites().isEmpty()) {
            sb.append(" Prerequisite(s) recommended first: ")
              .append(String.join(", ", item.getMissingPrerequisites()))
              .append(".");
        }

        return sb.toString();
    }

    private String determineNextAction(SkillRequirementGapResponse item) {
        String status = item.getStatus();
        String skillName = item.getSkillName();
        Integer currentLevel = item.getCurrentLevel();
        int requiredLevel = item.getRequiredLevel();

        return switch (status) {
            case "AT_BENCHMARK" -> "Maintain benchmark proficiency through practical application and real-world projects.";
            case "UNASSESSED" -> "Complete skill self-assessment to verify your current baseline proficiency.";
            case "SIGNIFICANT_GAP" -> {
                if ("BLOCKED_BY_PREREQUISITES".equals(item.getDependencyStatus()) && !item.getMissingPrerequisites().isEmpty()) {
                    yield "Strengthen prerequisite foundations in " + String.join(", ", item.getMissingPrerequisites())
                            + ", then build core " + skillName + " competencies toward Level " + requiredLevel + ".";
                }
                yield "Focus on core foundations in " + skillName + " to advance from Level "
                        + (currentLevel != null ? currentLevel : 0) + " toward Level " + requiredLevel + ".";
            }
            default -> "Bridge the remaining gap from Level " + currentLevel + " to benchmark Level "
                    + requiredLevel + " with targeted practice.";
        };
    }

    private int compareFocusOrder(SkillRequirementGapResponse a, SkillRequirementGapResponse b) {
        // 1. Priority rank descending (CRITICAL > HIGH > MEDIUM > LOW)
        int p = Integer.compare(priorityRank(b.getPriority()), priorityRank(a.getPriority()));
        if (p != 0) return p;

        // 2. Dependency ordering: BLOCKS_OTHER_REQUIREMENTS ahead of INDEPENDENT ahead of BLOCKED_BY_PREREQUISITES
        int depA = dependencyRank(a.getDependencyStatus());
        int depB = dependencyRank(b.getDependencyStatus());
        if (depA != depB) return Integer.compare(depB, depA);

        // 3. Essentiality descending
        int e = Boolean.compare(Boolean.TRUE.equals(b.getIsEssential()), Boolean.TRUE.equals(a.getIsEssential()));
        if (e != 0) return e;

        // 4. Assessed before Unassessed (actionable known gaps first when priority is equal)
        boolean aAssessed = a.getCurrentLevel() != null;
        boolean bAssessed = b.getCurrentLevel() != null;
        if (aAssessed != bAssessed) return aAssessed ? -1 : 1;

        // 5. Gap magnitude descending
        int gapA = a.getGap() != null ? a.getGap() : a.getRequiredLevel();
        int gapB = b.getGap() != null ? b.getGap() : b.getRequiredLevel();
        int g = Integer.compare(gapB, gapA);
        if (g != 0) return g;

        // 6. Skill name ascending for absolute determinism
        return a.getSkillName().compareToIgnoreCase(b.getSkillName());
    }

    private int dependencyRank(String status) {
        if ("BLOCKS_OTHER_REQUIREMENTS".equals(status)) return 3;
        if ("INDEPENDENT".equals(status)) return 2;
        if ("BLOCKED_BY_PREREQUISITES".equals(status)) return 1;
        return 0;
    }

    private List<FocusFirstItemResponse> generateFocusFirst(List<SkillRequirementGapResponse> requirements) {
        List<SkillRequirementGapResponse> candidates = requirements.stream()
                .filter(r -> !"AT_BENCHMARK".equals(r.getStatus()))
                .sorted(this::compareFocusOrder)
                .limit(5)
                .toList();

        List<FocusFirstItemResponse> items = new ArrayList<>();
        for (SkillRequirementGapResponse cand : candidates) {
            String focusReason;
            if ("BLOCKS_OTHER_REQUIREMENTS".equals(cand.getDependencyStatus()) && !cand.getUnblockedSkills().isEmpty()) {
                focusReason = "High-leverage prerequisite. Closing this gap unlocks downstream requirement(s): "
                        + String.join(", ", cand.getUnblockedSkills()) + ".";
            } else if (Boolean.TRUE.equals(cand.getIsEssential()) && "SIGNIFICANT_GAP".equals(cand.getStatus())) {
                focusReason = "Critical essential requirement with a " + cand.getGap() + "-level gap below target benchmark.";
            } else if (Boolean.TRUE.equals(cand.getIsEssential()) && "DEVELOPING".equals(cand.getStatus())) {
                focusReason = "Essential requirement near benchmark (" + cand.getGap() + " level away). Fast win to reach full benchmark.";
            } else if ("UNASSESSED".equals(cand.getStatus())) {
                focusReason = Boolean.TRUE.equals(cand.getIsEssential())
                        ? "Essential career requirement with no assessment on record. Assess to verify baseline."
                        : "Supporting career requirement with no assessment on record. Assess to verify baseline.";
            } else {
                focusReason = "Supporting skill with a " + cand.getGap() + "-level development gap.";
            }

            items.add(FocusFirstItemResponse.builder()
                    .skillId(cand.getSkillId())
                    .skillName(cand.getSkillName())
                    .categoryName(cand.getCategoryName())
                    .currentLevel(cand.getCurrentLevel())
                    .requiredLevel(cand.getRequiredLevel())
                    .gap(cand.getGap())
                    .status(cand.getStatus())
                    .priority(cand.getPriority())
                    .isEssential(cand.getIsEssential())
                    .focusReason(focusReason)
                    .nextAction(cand.getNextAction())
                    .dependencyStatus(cand.getDependencyStatus())
                    .unblockedSkills(cand.getUnblockedSkills())
                    .missingPrerequisites(cand.getMissingPrerequisites())
                    .build());
        }
        return items;
    }

    private List<CategoryDiagnosticResponse> generateCategoryDiagnostics(List<SkillRequirementGapResponse> requirements) {
        Map<String, List<SkillRequirementGapResponse>> byCategory = requirements.stream()
                .collect(Collectors.groupingBy(SkillRequirementGapResponse::getCategoryName, TreeMap::new, Collectors.toList()));

        List<CategoryDiagnosticResponse> diagnostics = new ArrayList<>();
        for (Map.Entry<String, List<SkillRequirementGapResponse>> entry : byCategory.entrySet()) {
            String catName = entry.getKey();
            List<SkillRequirementGapResponse> catReqs = entry.getValue();

            int total = catReqs.size();
            int assessed = 0;
            int atBenchmark = 0;
            int gapCount = 0;
            int unassessed = 0;
            double catTotalWeight = 0.0;
            double catFulfilledWeight = 0.0;

            for (SkillRequirementGapResponse r : catReqs) {
                double w = Boolean.TRUE.equals(r.getIsEssential()) ? 2.0 : 1.0;
                catTotalWeight += w;
                if ("UNASSESSED".equals(r.getStatus())) {
                    unassessed++;
                } else {
                    assessed++;
                    if ("AT_BENCHMARK".equals(r.getStatus())) {
                        atBenchmark++;
                        catFulfilledWeight += 1.0 * w;
                    } else {
                        gapCount++;
                        if (r.getCurrentLevel() != null && r.getRequiredLevel() > 0) {
                            double att = Math.min(1.0, (double) r.getCurrentLevel() / r.getRequiredLevel());
                            catFulfilledWeight += att * w;
                        }
                    }
                }
            }

            int categoryReadiness = catTotalWeight == 0 ? 0 : clamp((int) Math.round((catFulfilledWeight / catTotalWeight) * 100.0), 0, 100);

            diagnostics.add(CategoryDiagnosticResponse.builder()
                    .categoryName(catName)
                    .totalRequirements(total)
                    .assessedCount(assessed)
                    .atBenchmarkCount(atBenchmark)
                    .gapCount(gapCount)
                    .unassessedCount(unassessed)
                    .categoryReadiness(categoryReadiness)
                    .build());
        }

        return diagnostics;
    }

    private int priorityRank(String priority) {
        if (priority == null) return 0;
        return switch (priority.toUpperCase()) {
            case "CRITICAL" -> 4;
            case "HIGH" -> 3;
            case "MEDIUM" -> 2;
            case "LOW" -> 1;
            default -> 0;
        };
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
