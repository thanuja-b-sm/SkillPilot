package com.skillpilot.service.market;

import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@Slf4j
public class EscoIngestionAdapter {

    public static final String SOURCE_NAME = "ESCO";
    public static final String CURRENT_VERSION = "v1.2.1";

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class EscoOccupationRecord {
        private String escoUri;
        private String iscoCode;
        private String preferredLabel;
        private String description;
        private List<String> altLabels;
        private List<String> essentialSkillUris;
    }

    public List<EscoOccupationRecord> fetchEscoCatalog() {
        List<EscoOccupationRecord> records = new ArrayList<>();

        records.add(EscoOccupationRecord.builder()
                .escoUri("http://data.europa.eu/esco/occupation/2512.1")
                .iscoCode("2512")
                .preferredLabel("DevOps Engineer")
                .description("DevOps engineers coordinate software development and infrastructure operations using continuous integration and automated deployment.")
                .altLabels(Arrays.asList("Cloud Operations Specialist", "Release Engineer", "Continuous Delivery Specialist"))
                .essentialSkillUris(Arrays.asList("http://data.europa.eu/esco/skill/s1", "http://data.europa.eu/esco/skill/s2"))
                .build());

        records.add(EscoOccupationRecord.builder()
                .escoUri("http://data.europa.eu/esco/occupation/2512.2")
                .iscoCode("2512")
                .preferredLabel("Software Developer")
                .description("Software developers program, test and debug applications according to architectural specifications.")
                .altLabels(Arrays.asList("Application Engineer", "Computer Programmer", "Software Author"))
                .essentialSkillUris(Arrays.asList("http://data.europa.eu/esco/skill/s3", "http://data.europa.eu/esco/skill/s4"))
                .build());

        records.add(EscoOccupationRecord.builder()
                .escoUri("http://data.europa.eu/esco/occupation/2120.1")
                .iscoCode("2120")
                .preferredLabel("Data Scientist")
                .description("Data scientists extract business and scientific insights from structured and unstructured data using machine learning algorithms.")
                .altLabels(Arrays.asList("Big Data Scientist", "Data Miner", "Advanced Analytics Specialist"))
                .essentialSkillUris(Arrays.asList("http://data.europa.eu/esco/skill/s5", "http://data.europa.eu/esco/skill/s6"))
                .build());

        records.add(EscoOccupationRecord.builder()
                .escoUri("http://data.europa.eu/esco/occupation/2529.1")
                .iscoCode("2529")
                .preferredLabel("Cyber Security Specialist")
                .description("Cyber security specialists protect digital assets, networks and cloud infrastructure against unauthorized intrusion and vulnerability exploits.")
                .altLabels(Arrays.asList("IT Security Consultant", "Information Systems Auditor"))
                .essentialSkillUris(Arrays.asList("http://data.europa.eu/esco/skill/s7"))
                .build());

        return records;
    }
}
