package com.skillpilot;

import com.skillpilot.dto.response.LearningResourceResponse;
import com.skillpilot.entity.*;
import com.skillpilot.service.LearningResourceResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LearningResourceResolverTest {

    private LearningResourceResolver resolver;
    private Skill pythonSkill;
    private Skill sqlSkill;

    @BeforeEach
    void setUp() {
        resolver = new LearningResourceResolver();

        pythonSkill = Skill.builder()
                .id("python")
                .name("Python")
                .description("Python programming")
                .build();

        sqlSkill = Skill.builder()
                .id("sql")
                .name("SQL")
                .description("Relational database querying")
                .build();
    }

    @Test
    void testExactSkillMatchAndRelevanceRanking() {
        LearningResource r1 = LearningResource.builder()
                .id("r1")
                .title("Python Official Tutorial")
                .provider("Python Software Foundation")
                .url("https://docs.python.org/3/tutorial/")
                .resourceType(LearningResourceType.TUTORIAL)
                .difficulty(LearningResourceDifficulty.BEGINNER)
                .accessType(LearningResourceAccessType.FREE)
                .source("OFFICIAL_DOCS")
                .status(LearningResourceStatus.ACTIVE)
                .lastVerifiedAt(LocalDateTime.now())
                .build();

        LearningResource r2 = LearningResource.builder()
                .id("r2")
                .title("Advanced Python Metaclasses Reference")
                .provider("Python Community")
                .url("https://example.com/python-ref")
                .resourceType(LearningResourceType.REFERENCE)
                .difficulty(LearningResourceDifficulty.ADVANCED)
                .accessType(LearningResourceAccessType.FREE)
                .source("CURATED")
                .status(LearningResourceStatus.ACTIVE)
                .build();

        List<LearningResourceResolver.Candidate> candidates = List.of(
                new LearningResourceResolver.Candidate(r1, LearningResourceRelevance.PRIMARY, "Core syntax", null),
                new LearningResourceResolver.Candidate(r2, LearningResourceRelevance.REFERENCE, "Deep internals", null)
        );

        RoadmapTask task = RoadmapTask.builder()
                .id("task-1")
                .title("Learn Python basics")
                .taskType(RoadmapTaskType.LEARN)
                .build();

        List<LearningResourceResponse> results = resolver.resolve(task, pythonSkill, 1, candidates, 5);

        assertEquals(2, results.size());
        assertEquals("r1", results.get(0).getId(), "Official beginner tutorial must outrank advanced reference for beginner LEARN task");
        assertTrue(results.get(0).getMatchScore() > results.get(1).getMatchScore());
        assertNotNull(results.get(0).getWhyRecommended());
    }

    @Test
    void testTaskTypeSynergyPrioritizesPracticeResourcesForPracticeTask() {
        LearningResource tutorialRes = LearningResource.builder()
                .id("tut-1")
                .title("SQL Concept Reading")
                .provider("Mode Analytics")
                .url("https://mode.com/sql-tutorial/")
                .resourceType(LearningResourceType.TUTORIAL)
                .difficulty(LearningResourceDifficulty.BEGINNER)
                .accessType(LearningResourceAccessType.FREE)
                .source("CURATED")
                .status(LearningResourceStatus.ACTIVE)
                .build();

        LearningResource practiceRes = LearningResource.builder()
                .id("prac-1")
                .title("SQLBolt Interactive Exercises")
                .provider("SQLBolt")
                .url("https://sqlbolt.com/")
                .resourceType(LearningResourceType.PRACTICE)
                .difficulty(LearningResourceDifficulty.BEGINNER)
                .accessType(LearningResourceAccessType.FREE)
                .source("CURATED")
                .status(LearningResourceStatus.ACTIVE)
                .build();

        List<LearningResourceResolver.Candidate> candidates = List.of(
                new LearningResourceResolver.Candidate(tutorialRes, LearningResourceRelevance.PRIMARY, "Concepts", null),
                new LearningResourceResolver.Candidate(practiceRes, LearningResourceRelevance.PRIMARY, "Interactive exercises", null)
        );

        RoadmapTask practiceTask = RoadmapTask.builder()
                .id("task-prac")
                .title("Practice SQL JOINs and Aggregations")
                .taskType(RoadmapTaskType.PRACTICE)
                .build();

        List<LearningResourceResponse> results = resolver.resolve(practiceTask, sqlSkill, 2, candidates, 5);

        assertEquals(2, results.size());
        assertEquals("prac-1", results.get(0).getId(), "Interactive practice format must outrank reading tutorial for PRACTICE task");
    }

    @Test
    void testInactiveAndUnavailableResourcesAreExcluded() {
        LearningResource active = LearningResource.builder()
                .id("act-1")
                .title("Active Git Guide")
                .provider("Git SCM")
                .url("https://git-scm.com/book/en/v2")
                .resourceType(LearningResourceType.BOOK)
                .status(LearningResourceStatus.ACTIVE)
                .build();

        LearningResource unavailable = LearningResource.builder()
                .id("unavail-1")
                .title("Dead Link Resource")
                .provider("Broken Host")
                .url("https://broken.invalid/course")
                .resourceType(LearningResourceType.COURSE)
                .status(LearningResourceStatus.UNAVAILABLE)
                .build();

        LearningResource archived = LearningResource.builder()
                .id("arch-1")
                .title("Old Deprecated Python 2 Guide")
                .provider("Old Host")
                .url("https://example.com/py2")
                .resourceType(LearningResourceType.TUTORIAL)
                .status(LearningResourceStatus.ARCHIVED)
                .build();

        List<LearningResourceResolver.Candidate> candidates = List.of(
                new LearningResourceResolver.Candidate(active, LearningResourceRelevance.PRIMARY, null, null),
                new LearningResourceResolver.Candidate(unavailable, LearningResourceRelevance.PRIMARY, null, null),
                new LearningResourceResolver.Candidate(archived, LearningResourceRelevance.PRIMARY, null, null)
        );

        List<LearningResourceResponse> results = resolver.resolve(null, pythonSkill, 2, candidates, 5);

        assertEquals(1, results.size());
        assertEquals("act-1", results.get(0).getId());
    }

    @Test
    void testDifficultySynergyPrefersAdvancedForLevel5() {
        LearningResource beg = LearningResource.builder()
                .id("b1")
                .title("Introductory Concepts")
                .provider("Intro Academy")
                .url("https://example.com/intro")
                .resourceType(LearningResourceType.TUTORIAL)
                .difficulty(LearningResourceDifficulty.BEGINNER)
                .status(LearningResourceStatus.ACTIVE)
                .build();

        LearningResource adv = LearningResource.builder()
                .id("a1")
                .title("Advanced Architecture & Internals")
                .provider("Adv Institute")
                .url("https://example.com/adv")
                .resourceType(LearningResourceType.TUTORIAL)
                .difficulty(LearningResourceDifficulty.ADVANCED)
                .status(LearningResourceStatus.ACTIVE)
                .build();

        List<LearningResourceResolver.Candidate> candidates = List.of(
                new LearningResourceResolver.Candidate(beg, LearningResourceRelevance.PRIMARY, null, null),
                new LearningResourceResolver.Candidate(adv, LearningResourceRelevance.PRIMARY, null, null)
        );

        List<LearningResourceResponse> results = resolver.resolve(null, pythonSkill, 5, candidates, 5);

        assertEquals(2, results.size());
        assertEquals("a1", results.get(0).getId(), "Advanced resource must rank higher for level 5 requirement");
    }

    @Test
    void testExplicitTaskRelationOutranksSkillLevelMapping() {
        LearningResource genericSkillRes = LearningResource.builder()
                .id("gen-1")
                .title("General Docker Overview")
                .provider("General")
                .url("https://example.com/docker-gen")
                .resourceType(LearningResourceType.TUTORIAL)
                .status(LearningResourceStatus.ACTIVE)
                .build();

        LearningResource taskSpecificRes = LearningResource.builder()
                .id("spec-1")
                .title("Direct Task Dockerfile Lab")
                .provider("Lab Provider")
                .url("https://example.com/docker-lab")
                .resourceType(LearningResourceType.PRACTICE)
                .status(LearningResourceStatus.ACTIVE)
                .build();

        List<LearningResourceResolver.Candidate> candidates = List.of(
                new LearningResourceResolver.Candidate(genericSkillRes, LearningResourceRelevance.PRIMARY, null, null),
                new LearningResourceResolver.Candidate(taskSpecificRes, null, null, LearningResourceRelevance.PRIMARY)
        );

        List<LearningResourceResponse> results = resolver.resolve(null, null, 2, candidates, 5);

        assertEquals("spec-1", results.get(0).getId(), "Explicit task link must outrank generic skill link");
    }
}
