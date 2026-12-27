package com.skillpilot.service.market;

import com.skillpilot.entity.CareerExternalMapping;
import com.skillpilot.repository.CareerExternalMappingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class CareerCrosswalkValidationTest {

    @Autowired
    private CareerExternalMappingRepository mappingRepository;

    @Test
    void erroneousV26MappingsAreSupersededWithoutDeletion() {
        CareerExternalMapping oldMle = mappingRepository.findById("cem-mle-onet").orElseThrow();
        assertEquals("15-2099.01", oldMle.getExternalId());
        assertEquals("SUPERSEDED_INCORRECT_CODE", oldMle.getReviewStatus());
        assertEquals("LOW", oldMle.getMappingConfidence());

        CareerExternalMapping oldCld = mappingRepository.findById("cem-cld-onet").orElseThrow();
        assertEquals("15-1254.00", oldCld.getExternalId());
        assertEquals("SUPERSEDED_INCORRECT_CODE", oldCld.getReviewStatus());
        assertEquals("LOW", oldCld.getMappingConfidence());
    }

    @Test
    void escoMappingsPreservedAsHistoricalRetiredProvider() {
        List<CareerExternalMapping> esco = mappingRepository.findBySource("ESCO");
        assertEquals(5, esco.size());
        assertTrue(esco.stream().allMatch(m -> "HISTORICAL_RETIRED_PROVIDER".equals(m.getReviewStatus())));
    }

    @Test
    void allTwelveCareersHaveActiveOnetAndBlsMappings() {
        List<String> expectedCareers = List.of(
                "software-engineer", "backend-developer", "frontend-developer",
                "data-analyst", "data-scientist", "data-engineer",
                "machine-learning-engineer", "cloud-devops-engineer",
                "cybersecurity-analyst", "ai-solutions-engineer",
                "ui-ux-designer", "bi-analyst"
        );
        List<CareerExternalMapping> onet = mappingRepository.findBySource("ONET");
        List<CareerExternalMapping> bls = mappingRepository.findBySource("BLS");

        for (String cid : expectedCareers) {
            assertTrue(onet.stream().anyMatch(m ->
                    cid.equals(m.getCareerId()) && !"SUPERSEDED_INCORRECT_CODE".equals(m.getReviewStatus())),
                    "Missing active O*NET 31.1 mapping for " + cid);
            assertTrue(bls.stream().anyMatch(m -> cid.equals(m.getCareerId())),
                    "Missing BLS SOC mapping for " + cid);
        }
    }
}
