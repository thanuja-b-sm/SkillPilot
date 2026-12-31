package com.skillpilot.service;

import com.skillpilot.dto.response.LearningResourceResponse;
import com.skillpilot.entity.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Pure deterministic resolver for matching and ranking learning resources
 * to skills and roadmap tasks without machine learning, embeddings, or non-deterministic heuristics.
 */
@Component
@Slf4j
public class LearningResourceResolver {

    public static class Candidate {
        public final LearningResource resource;
        public final LearningResourceRelevance skillRelevance;
        public final String coverage;
        public final LearningResourceRelevance taskRelationship;
        public double score;
        public String whyRecommended;

        public Candidate(LearningResource resource, 
                         LearningResourceRelevance skillRelevance, 
                         String coverage,
                         LearningResourceRelevance taskRelationship) {
            this.resource = resource;
            this.skillRelevance = skillRelevance != null ? skillRelevance : LearningResourceRelevance.PRIMARY;
            this.coverage = coverage;
            this.taskRelationship = taskRelationship;
            this.score = 0.0;
        }
    }

    /**
     * Resolves and ranks learning resources for a roadmap task and target skill.
     *
     * @param task target roadmap task (may be null if skill-only lookup)
     * @param skill target skill (may be null if task milestone has no skill)
     * @param targetLevel learner or requirement target level (1-5)
     * @param candidates list of eligible active candidate resources
     * @param limit maximum resources to return
     * @return ranked list of LearningResourceResponse
     */
    public List<LearningResourceResponse> resolve(
            RoadmapTask task, 
            Skill skill, 
            Integer targetLevel, 
            List<Candidate> candidates, 
            int limit) {

        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        // Filter: Active resources only
        List<Candidate> activeCandidates = candidates.stream()
                .filter(c -> c.resource != null && c.resource.getStatus() == LearningResourceStatus.ACTIVE)
                .collect(Collectors.toList());

        RoadmapTaskType taskType = task != null ? task.getTaskType() : null;
        int level = targetLevel != null ? targetLevel : 2;

        for (Candidate c : activeCandidates) {
            double score = 0.0;
            LearningResource r = c.resource;

            // 1. Explicit task link (highest weight)
            if (c.taskRelationship != null) {
                switch (c.taskRelationship) {
                    case PRIMARY -> score += 150.0;
                    case SECONDARY -> score += 120.0;
                    case REFERENCE -> score += 90.0;
                }
            } else {
                // 2. Skill mapping relevance
                switch (c.skillRelevance) {
                    case PRIMARY -> score += 100.0;
                    case SECONDARY -> score += 75.0;
                    case REFERENCE -> score += 60.0;
                }
            }

            // 3. Task Type Synergy
            if (taskType != null) {
                score += computeTaskTypeSynergy(taskType, r.getResourceType());
            }

            // 4. Difficulty Alignment
            score += computeDifficultyAlignment(level, r.getDifficulty());

            // 5. Source trust & verification
            if ("OFFICIAL_DOCS".equalsIgnoreCase(r.getSource())) {
                score += 15.0;
            } else if ("CURATED".equalsIgnoreCase(r.getSource())) {
                score += 10.0;
            }

            if ("VERIFIED".equalsIgnoreCase(r.getVerificationStatus())) {
                score += 10.0;
            } else if ("UNAVAILABLE".equalsIgnoreCase(r.getVerificationStatus())) {
                score -= 25.0;
            }

            if (r.getAccessType() == LearningResourceAccessType.FREE) {
                score += 5.0;
            }

            c.score = score;
            c.whyRecommended = buildWhyRecommended(r, skill, taskType, level, c.coverage);
        }

        // Sort deterministically: score desc, title asc, id asc
        activeCandidates.sort((a, b) -> {
            int cmp = Double.compare(b.score, a.score);
            if (cmp != 0) return cmp;
            cmp = a.resource.getTitle().compareToIgnoreCase(b.resource.getTitle());
            if (cmp != 0) return cmp;
            return a.resource.getId().compareTo(b.resource.getId());
        });

        // Take top limit
        List<Candidate> selected = activeCandidates.stream()
                .limit(limit)
                .collect(Collectors.toList());

        return selected.stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    private double computeTaskTypeSynergy(RoadmapTaskType taskType, LearningResourceType resourceType) {
        if (taskType == null || resourceType == null) return 0.0;
        return switch (taskType) {
            case LEARN -> switch (resourceType) {
                case TUTORIAL -> 30.0;
                case COURSE -> 25.0;
                case DOCUMENTATION -> 20.0;
                case BOOK -> 15.0;
                default -> 5.0;
            };
            case PRACTICE -> switch (resourceType) {
                case PRACTICE -> 35.0;
                case PROJECT -> 30.0;
                case TUTORIAL -> 20.0;
                default -> 5.0;
            };
            case BUILD -> switch (resourceType) {
                case PROJECT -> 35.0;
                case DOCUMENTATION -> 25.0;
                case PRACTICE -> 20.0;
                case TUTORIAL -> 15.0;
                default -> 5.0;
            };
            case REVIEW, VALIDATE -> switch (resourceType) {
                case REFERENCE -> 35.0;
                case DOCUMENTATION -> 30.0;
                case ARTICLE -> 20.0;
                default -> 5.0;
            };
            case ASSESS -> switch (resourceType) {
                case PRACTICE -> 35.0;
                case REFERENCE -> 25.0;
                default -> 5.0;
            };
            default -> 10.0;
        };
    }

    private double computeDifficultyAlignment(int targetLevel, LearningResourceDifficulty diff) {
        if (diff == null || diff == LearningResourceDifficulty.ALL_LEVELS) {
            return 20.0;
        }
        if (targetLevel <= 2) {
            // Beginner stage
            return switch (diff) {
                case BEGINNER -> 25.0;
                case INTERMEDIATE -> 10.0;
                case ADVANCED -> 0.0;
                default -> 15.0;
            };
        } else if (targetLevel == 3) {
            // Intermediate stage
            return switch (diff) {
                case INTERMEDIATE -> 25.0;
                case BEGINNER -> 10.0;
                case ADVANCED -> 10.0;
                default -> 15.0;
            };
        } else {
            // Advanced stage (4-5)
            return switch (diff) {
                case ADVANCED -> 25.0;
                case INTERMEDIATE -> 20.0;
                case BEGINNER -> 0.0;
                default -> 15.0;
            };
        }
    }

    private String buildWhyRecommended(LearningResource r, Skill skill, RoadmapTaskType taskType, int targetLevel, String coverage) {
        String skillName = skill != null ? skill.getName() : "this topic";
        String formatDesc = switch (r.getResourceType()) {
            case DOCUMENTATION -> "Official documentation reference";
            case TUTORIAL -> "Guided hands-on tutorial";
            case PRACTICE -> "Interactive practice exercises";
            case COURSE -> "Structured foundational course";
            case REFERENCE -> "Canonical architecture & reference guide";
            case BOOK -> "Comprehensive deep-dive textbook";
            case PROJECT -> "Real-world project implementation guide";
            case ARTICLE -> "Expert conceptual overview";
            case VIDEO -> "Visual demonstration and walkthrough";
        };

        if (coverage != null && !coverage.isBlank()) {
            return String.format("%s from %s covering %s for %s.", formatDesc, r.getProvider(), coverage.toLowerCase(), skillName);
        }

        if (taskType == RoadmapTaskType.PRACTICE) {
            return String.format("%s from %s tailored for active practice in %s.", formatDesc, r.getProvider(), skillName);
        } else if (taskType == RoadmapTaskType.BUILD) {
            return String.format("%s from %s providing architectural patterns to build with %s.", formatDesc, r.getProvider(), skillName);
        } else if (targetLevel <= 2) {
            return String.format("%s from %s covering beginner fundamentals for %s.", formatDesc, r.getProvider(), skillName);
        } else {
            return String.format("%s from %s aligned with proficiency goals for %s.", formatDesc, r.getProvider(), skillName);
        }
    }

    private LearningResourceResponse toResponse(Candidate c) {
        LearningResource r = c.resource;
        return LearningResourceResponse.builder()
                .id(r.getId())
                .title(r.getTitle())
                .provider(r.getProvider())
                .url(r.getUrl())
                .resourceType(r.getResourceType().name())
                .description(r.getDescription())
                .difficulty(r.getDifficulty().name())
                .language(r.getLanguage())
                .estimatedMinutes(r.getEstimatedMinutes())
                .accessType(r.getAccessType().name())
                .isFree(r.getIsFree())
                .source(r.getSource())
                .status(r.getStatus().name())
                .lastVerifiedAt(r.getLastVerifiedAt())
                .verificationStatus(r.getVerificationStatus() != null ? r.getVerificationStatus() : "UNVERIFIED")
                .verificationMethod(r.getVerificationMethod() != null ? r.getVerificationMethod() : "NONE")
                .lastVerificationAttemptAt(r.getLastVerificationAttemptAt())
                .lastHttpStatus(r.getLastHttpStatus())
                .finalCanonicalUrl(r.getFinalCanonicalUrl())
                .verificationFailureReason(r.getVerificationFailureReason())
                .verifierVersion(r.getVerifierVersion())
                .sourceAuthority(r.getSourceAuthority() != null ? r.getSourceAuthority() : "CURATED_REFERENCE")
                .relevance(c.taskRelationship != null ? c.taskRelationship.name() : c.skillRelevance.name())
                .coverage(c.coverage)
                .whyRecommended(c.whyRecommended)
                .matchScore(c.score)
                .isSaved(false)
                .isOpened(false)
                .userFeedback(null)
                .mappedSkillIds(r.getResourceSkills() != null 
                        ? r.getResourceSkills().stream().map(s -> s.getSkill().getId()).collect(Collectors.toList())
                        : Collections.emptyList())
                .build();
    }
}
