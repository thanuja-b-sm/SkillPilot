package com.skillpilot;

import com.skillpilot.dto.response.RelevantSkillResponse;
import com.skillpilot.dto.response.SkillCategoryResponse;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.CareerSkillRequirement;
import com.skillpilot.entity.Skill;
import com.skillpilot.entity.SkillCategory;
import com.skillpilot.repository.*;
import com.skillpilot.service.SkillService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class RelevantSkillsTest {

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private SkillCategoryRepository categoryRepository;

    @Mock
    private CareerSkillRequirementRepository requirementRepository;

    @Mock
    private QuestionSkillMappingRepository mappingRepository;

    @Mock
    private UserCareerInterestRepository userCareerInterestRepository;

    @Mock
    private UserSkillRepository userSkillRepository;

    @InjectMocks
    private SkillService skillService;

    private Career career1;
    private Career career2;
    private SkillCategory catDev;
    private SkillCategory catData;
    private Skill skillJava;
    private Skill skillSql;

    @BeforeEach
    void setUp() {
        career1 = Career.builder().id("c1").title("Backend Engineer").isActive(true).build();
        career2 = Career.builder().id("c2").title("Data Engineer").isActive(true).build();

        catDev = SkillCategory.builder().id("cat-prog-dev").name("Programming & Development").build();
        catData = SkillCategory.builder().id("cat-data-analytics").name("Data & Analytics").build();

        skillJava = Skill.builder().id("s-java").name("Java").skillCategory(catDev).isActive(true).build();
        skillSql = Skill.builder().id("s-sql").name("SQL").skillCategory(catData).isActive(true).build();
    }

    @Test
    void testRelevantSkillsDeduplicationAndRanking() {
        // SQL is in both c1 and c2 (appearance count 2)
        // Java is only in c1 (appearance count 1)
        CareerSkillRequirement req1 = CareerSkillRequirement.builder().career(career1).skill(skillJava).requiredLevel(3).isEssential(false).build();
        CareerSkillRequirement req2 = CareerSkillRequirement.builder().career(career1).skill(skillSql).requiredLevel(4).isEssential(true).build();
        CareerSkillRequirement req3 = CareerSkillRequirement.builder().career(career2).skill(skillSql).requiredLevel(3).isEssential(false).build();

        when(requirementRepository.findByCareerId("c1")).thenReturn(List.of(req1, req2));
        when(requirementRepository.findByCareerId("c2")).thenReturn(List.of(req3));

        List<RelevantSkillResponse> responses = skillService.getRelevantSkills(List.of("c1", "c2"), null);

        assertNotNull(responses);
        assertEquals(2, responses.size());

        // SQL should rank first because appearanceCount is 2
        RelevantSkillResponse first = responses.get(0);
        assertEquals("SQL", first.getName());
        assertEquals("SQL", first.getSkillName());
        assertEquals("cat-data-analytics", first.getCategoryId());
        assertEquals("Data & Analytics", first.getCategoryName());
        assertEquals(2, first.getAppearanceCount());
        assertTrue(first.getReason().contains("Relevant to 2 of your selected career directions"));

        // Java should rank second
        RelevantSkillResponse second = responses.get(1);
        assertEquals("Java", second.getName());
        assertEquals("cat-prog-dev", second.getCategoryId());
        assertEquals("Programming & Development", second.getCategoryName());
        assertEquals(1, second.getAppearanceCount());
    }

    @Test
    void testGetActiveCategories() {
        when(categoryRepository.findByIsActiveTrueOrderByDisplayOrderAsc()).thenReturn(List.of(catDev, catData));
        when(skillRepository.findByIsActiveTrue()).thenReturn(List.of(skillJava, skillSql));

        List<SkillCategoryResponse> categories = skillService.getActiveCategories();
        assertNotNull(categories);
        assertEquals(2, categories.size());
        assertEquals("Programming & Development", categories.get(0).getName());
        assertEquals(1, categories.get(0).getSkillCount());
        assertEquals("Data & Analytics", categories.get(1).getName());
        assertEquals(1, categories.get(1).getSkillCount());
    }

    @Test
    void testEmptyCareerIdsReturnsEmpty() {
        List<RelevantSkillResponse> responses = skillService.getRelevantSkills(List.of(), null);
        assertNotNull(responses);
        assertTrue(responses.isEmpty());
    }

    @Test
    void testRelevantSkillsWithWeightedCareerPreferences() {
        Career career3 = Career.builder().id("c3").title("DevOps").isActive(true).build();
        Skill skillDocker = Skill.builder().id("s-docker").name("Docker").skillCategory(catDev).isActive(true).build();

        CareerSkillRequirement reqJava = CareerSkillRequirement.builder().career(career1).skill(skillJava).requiredLevel(3).isEssential(false).build();
        CareerSkillRequirement reqSql = CareerSkillRequirement.builder().career(career2).skill(skillSql).requiredLevel(3).isEssential(false).build();
        CareerSkillRequirement reqDocker = CareerSkillRequirement.builder().career(career3).skill(skillDocker).requiredLevel(3).isEssential(false).build();

        when(requirementRepository.findByCareerId("c1")).thenReturn(List.of(reqJava));
        when(requirementRepository.findByCareerId("c2")).thenReturn(List.of(reqSql));

        // c1 is INTERESTED (1.0), c2 is MAYBE (0.5), c3 is NOT_FOR_ME (0.0)
        com.skillpilot.dto.request.RelevantSkillsRequest request = com.skillpilot.dto.request.RelevantSkillsRequest.builder()
                .careerPreferences(java.util.Map.of(
                        "c1", "INTERESTED",
                        "c2", "MAYBE",
                        "c3", "NOT_FOR_ME"
                ))
                .build();

        List<RelevantSkillResponse> responses = skillService.getRelevantSkills(request, null);

        assertNotNull(responses);
        assertEquals(2, responses.size(), "Should only include skills from c1 and c2, c3 must be excluded");

        // Java has weight 1.0 (from INTERESTED career)
        RelevantSkillResponse first = responses.get(0);
        assertEquals("Java", first.getName());
        assertEquals(1.0, first.getWeightScore());

        // SQL has weight 0.5 (from MAYBE career)
        RelevantSkillResponse second = responses.get(1);
        assertEquals("SQL", second.getName());
        assertEquals(0.5, second.getWeightScore());

        // c3 was NOT_FOR_ME so Docker is never returned
        assertTrue(responses.stream().noneMatch(s -> "Docker".equals(s.getName())));
    }
}
