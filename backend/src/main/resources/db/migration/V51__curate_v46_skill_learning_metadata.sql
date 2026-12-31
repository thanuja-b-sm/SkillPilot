-- =============================================================================
-- V51: Phase 8.2 — Curated Learning Metadata for the 10 V46 Canonical Skills
-- =============================================================================
-- Strictly additive, idempotent, duplicate-safe migration on top of V50.
-- Does NOT modify existing skills, student evidence, Phase 4 evaluations,
-- roadmaps, or existing learning resources.
-- All new learning_resources honestly start as UNVERIFIED / NONE.
-- Effort hours are SME provisional estimates with explicit confidence (LOW/MEDIUM).
-- Compatible with MySQL 8.0.42 and H2 2.2.224 (MODE=MySQL).

-- -----------------------------------------------------------------------------
-- 1. SKILL LEARNING PROFILES (10 V46 skills; no overwrite of existing rows)
-- -----------------------------------------------------------------------------
INSERT INTO skill_learning_profiles (id, skill_id, difficulty, estimated_hours_per_level, validation_hours, is_active, provenance, confidence)
SELECT 'slp-automated-testing', 'automated-testing', 'INTERMEDIATE', 12, 4, TRUE, 'SME_REVIEWED', 'LOW'
WHERE EXISTS (SELECT 1 FROM skills WHERE id = 'automated-testing')
  AND NOT EXISTS (SELECT 1 FROM skill_learning_profiles WHERE skill_id = 'automated-testing');

INSERT INTO skill_learning_profiles (id, skill_id, difficulty, estimated_hours_per_level, validation_hours, is_active, provenance, confidence)
SELECT 'slp-digital-forensics', 'digital-forensics', 'ADVANCED', 16, 5, TRUE, 'SME_REVIEWED', 'LOW'
WHERE EXISTS (SELECT 1 FROM skills WHERE id = 'digital-forensics')
  AND NOT EXISTS (SELECT 1 FROM skill_learning_profiles WHERE skill_id = 'digital-forensics');

INSERT INTO skill_learning_profiles (id, skill_id, difficulty, estimated_hours_per_level, validation_hours, is_active, provenance, confidence)
SELECT 'slp-embedded-hardware-systems', 'embedded-hardware-systems', 'ADVANCED', 16, 6, TRUE, 'SME_REVIEWED', 'LOW'
WHERE EXISTS (SELECT 1 FROM skills WHERE id = 'embedded-hardware-systems')
  AND NOT EXISTS (SELECT 1 FROM skill_learning_profiles WHERE skill_id = 'embedded-hardware-systems');

INSERT INTO skill_learning_profiles (id, skill_id, difficulty, estimated_hours_per_level, validation_hours, is_active, provenance, confidence)
SELECT 'slp-it-governance', 'it-governance', 'INTERMEDIATE', 10, 3, TRUE, 'SME_REVIEWED', 'LOW'
WHERE EXISTS (SELECT 1 FROM skills WHERE id = 'it-governance')
  AND NOT EXISTS (SELECT 1 FROM skill_learning_profiles WHERE skill_id = 'it-governance');

INSERT INTO skill_learning_profiles (id, skill_id, difficulty, estimated_hours_per_level, validation_hours, is_active, provenance, confidence)
SELECT 'slp-it-service-management', 'it-service-management', 'BEGINNER', 8, 2, TRUE, 'SME_REVIEWED', 'LOW'
WHERE EXISTS (SELECT 1 FROM skills WHERE id = 'it-service-management')
  AND NOT EXISTS (SELECT 1 FROM skill_learning_profiles WHERE skill_id = 'it-service-management');

INSERT INTO skill_learning_profiles (id, skill_id, difficulty, estimated_hours_per_level, validation_hours, is_active, provenance, confidence)
SELECT 'slp-networking-fundamentals', 'networking-fundamentals', 'BEGINNER', 12, 3, TRUE, 'SME_REVIEWED', 'MEDIUM'
WHERE EXISTS (SELECT 1 FROM skills WHERE id = 'networking-fundamentals')
  AND NOT EXISTS (SELECT 1 FROM skill_learning_profiles WHERE skill_id = 'networking-fundamentals');

INSERT INTO skill_learning_profiles (id, skill_id, difficulty, estimated_hours_per_level, validation_hours, is_active, provenance, confidence)
SELECT 'slp-operating-systems-admin', 'operating-systems-admin', 'INTERMEDIATE', 14, 4, TRUE, 'SME_REVIEWED', 'LOW'
WHERE EXISTS (SELECT 1 FROM skills WHERE id = 'operating-systems-admin')
  AND NOT EXISTS (SELECT 1 FROM skill_learning_profiles WHERE skill_id = 'operating-systems-admin');

INSERT INTO skill_learning_profiles (id, skill_id, difficulty, estimated_hours_per_level, validation_hours, is_active, provenance, confidence)
SELECT 'slp-requirements-engineering', 'requirements-engineering', 'INTERMEDIATE', 10, 3, TRUE, 'SME_REVIEWED', 'LOW'
WHERE EXISTS (SELECT 1 FROM skills WHERE id = 'requirements-engineering')
  AND NOT EXISTS (SELECT 1 FROM skill_learning_profiles WHERE skill_id = 'requirements-engineering');

INSERT INTO skill_learning_profiles (id, skill_id, difficulty, estimated_hours_per_level, validation_hours, is_active, provenance, confidence)
SELECT 'slp-technical-documentation', 'technical-documentation', 'BEGINNER', 8, 2, TRUE, 'SME_REVIEWED', 'MEDIUM'
WHERE EXISTS (SELECT 1 FROM skills WHERE id = 'technical-documentation')
  AND NOT EXISTS (SELECT 1 FROM skill_learning_profiles WHERE skill_id = 'technical-documentation');

INSERT INTO skill_learning_profiles (id, skill_id, difficulty, estimated_hours_per_level, validation_hours, is_active, provenance, confidence)
SELECT 'slp-telecom-systems', 'telecom-systems', 'ADVANCED', 16, 5, TRUE, 'SME_REVIEWED', 'LOW'
WHERE EXISTS (SELECT 1 FROM skills WHERE id = 'telecom-systems')
  AND NOT EXISTS (SELECT 1 FROM skill_learning_profiles WHERE skill_id = 'telecom-systems');

-- -----------------------------------------------------------------------------
-- 2. DEFENSIBLE ACYCLIC PREREQUISITES (3 edges; no fabricated dependencies)
-- -----------------------------------------------------------------------------
INSERT INTO skill_prerequisites (id, skill_id, prerequisite_skill_id, priority_order, is_active)
SELECT 'prereq-dfir-sec', 'digital-forensics', 'security-fundamentals', 1, TRUE
WHERE EXISTS (SELECT 1 FROM skills WHERE id = 'digital-forensics')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'security-fundamentals')
  AND NOT EXISTS (SELECT 1 FROM skill_prerequisites WHERE skill_id = 'digital-forensics' AND prerequisite_skill_id = 'security-fundamentals');

INSERT INTO skill_prerequisites (id, skill_id, prerequisite_skill_id, priority_order, is_active)
SELECT 'prereq-osadmin-lin', 'operating-systems-admin', 'linux', 1, TRUE
WHERE EXISTS (SELECT 1 FROM skills WHERE id = 'operating-systems-admin')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'linux')
  AND NOT EXISTS (SELECT 1 FROM skill_prerequisites WHERE skill_id = 'operating-systems-admin' AND prerequisite_skill_id = 'linux');

INSERT INTO skill_prerequisites (id, skill_id, prerequisite_skill_id, priority_order, is_active)
SELECT 'prereq-telecom-net', 'telecom-systems', 'networking-fundamentals', 1, TRUE
WHERE EXISTS (SELECT 1 FROM skills WHERE id = 'telecom-systems')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'networking-fundamentals')
  AND NOT EXISTS (SELECT 1 FROM skill_prerequisites WHERE skill_id = 'telecom-systems' AND prerequisite_skill_id = 'networking-fundamentals');

-- -----------------------------------------------------------------------------
-- 3. CURATED LEARNING RESOURCES (16 rows; ALL start UNVERIFIED / NONE)
-- -----------------------------------------------------------------------------
INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-istqb-ctfl', 'ISTQB Certified Tester Foundation Level (CTFL)', 'ISTQB', 'https://istqb.org/', 'REFERENCE', 'Official software testing foundation syllabus covering test principles, techniques, and automation context.', 'BEGINNER', 'en', 'FREE', TRUE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'STANDARDS_BODY'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://istqb.org/');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-playwright-docs', 'Playwright End-to-End Testing Documentation', 'Microsoft / Playwright', 'https://playwright.dev', 'DOCUMENTATION', 'Official documentation for reliable automated browser testing and assertions.', 'INTERMEDIATE', 'en', 'FREE', TRUE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'OFFICIAL_DOCUMENTATION'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://playwright.dev');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-nist-800-86', 'NIST SP 800-86: Forensic Techniques in Incident Response', 'NIST CSRC', 'https://csrc.nist.gov/pubs/sp/800/86/final', 'REFERENCE', 'Practical federal guidance on collecting, examining, and analyzing digital forensic evidence.', 'INTERMEDIATE', 'en', 'FREE', TRUE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'STANDARDS_BODY'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://csrc.nist.gov/pubs/sp/800/86/final');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-nist-800-61r3', 'NIST SP 800-61 Rev. 3: Incident Response Recommendations', 'NIST CSRC', 'https://csrc.nist.gov/pubs/sp/800/61/r3/final', 'REFERENCE', 'Cybersecurity incident response framework aligned with NIST CSF 2.0.', 'INTERMEDIATE', 'en', 'FREE', TRUE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'STANDARDS_BODY'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://csrc.nist.gov/pubs/sp/800/61/r3/final');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-arduino-docs', 'Arduino Official Documentation', 'Arduino', 'https://docs.arduino.cc/', 'DOCUMENTATION', 'Official microcontroller hardware, pinout, memory, and embedded programming documentation.', 'BEGINNER', 'en', 'FREE', TRUE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'OFFICIAL_DOCUMENTATION'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://docs.arduino.cc/');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-nist-csf2', 'NIST Cybersecurity Framework (CSF) 2.0', 'NIST', 'https://www.nist.gov/cybersecurity-framework', 'REFERENCE', 'Standard risk governance framework including the Govern function for enterprise oversight.', 'INTERMEDIATE', 'en', 'FREE', TRUE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'STANDARDS_BODY'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://www.nist.gov/cybersecurity-framework');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-isaca-cobit', 'ISACA COBIT Enterprise IT Governance Overview', 'ISACA', 'https://www.isaca.org', 'REFERENCE', 'Primary industry framework hub for enterprise I&T governance and management objectives.', 'INTERMEDIATE', 'en', 'FREE', TRUE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'STANDARDS_BODY'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://www.isaca.org');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-itil4-peoplecert', 'ITIL 4 Service Management Framework (PeopleCert)', 'PeopleCert', 'https://www.peoplecert.org', 'REFERENCE', 'Official home of the ITIL 4 Service Value System and IT service management practices.', 'BEGINNER', 'en', 'FREEMIUM', FALSE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'STANDARDS_BODY'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://www.peoplecert.org');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-cisco-netacad', 'Cisco Networking Academy (Networking Basics)', 'Cisco', 'https://www.netacad.com', 'COURSE', 'Structured introductory curriculum covering IP addressing, network media, routing, and troubleshooting.', 'BEGINNER', 'en', 'FREE', TRUE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'OFFICIAL_DOCUMENTATION'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://www.netacad.com');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-ietf-datatracker', 'IETF Datatracker (TCP/IP & HTTP Standards)', 'IETF', 'https://datatracker.ietf.org', 'REFERENCE', 'Official repository for internet protocol standards including TCP (RFC 9293) and HTTP specifications.', 'INTERMEDIATE', 'en', 'FREE', TRUE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'STANDARDS_BODY'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://datatracker.ietf.org');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-mslearn-adds', 'Active Directory Domain Services Overview', 'Microsoft Learn', 'https://learn.microsoft.com/en-us/windows-server/identity/ad-ds/active-directory-domain-services', 'DOCUMENTATION', 'Official documentation for Windows Server identity, directory services, and group policy management.', 'INTERMEDIATE', 'en', 'FREE', TRUE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'OFFICIAL_DOCUMENTATION'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://learn.microsoft.com/en-us/windows-server/identity/ad-ds/active-directory-domain-services');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-redhat-docs', 'Red Hat Enterprise Linux Documentation Hub', 'Red Hat', 'https://docs.redhat.com/', 'DOCUMENTATION', 'Official system administration manuals for enterprise Linux storage, networking, and security.', 'INTERMEDIATE', 'en', 'FREE', TRUE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'OFFICIAL_DOCUMENTATION'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://docs.redhat.com/');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-ireb-cpre', 'IREB CPRE Requirements Engineering Hub', 'IREB', 'https://cpre.ireb.org/', 'REFERENCE', 'Official syllabi and handbooks for requirements elicitation, modeling, and management.', 'INTERMEDIATE', 'en', 'FREE', TRUE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'STANDARDS_BODY'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://cpre.ireb.org/');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-ieee-standards', 'IEEE Standards Association (ISO/IEC/IEEE 29148)', 'IEEE', 'https://standards.ieee.org/', 'REFERENCE', 'International standards portal covering requirements engineering lifecycle processes (29148).', 'ADVANCED', 'en', 'PAID', FALSE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'STANDARDS_BODY'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://standards.ieee.org/');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-google-techwriting', 'Google Technical Writing Courses for Developers', 'Google', 'https://developers.google.com/tech-writing', 'COURSE', 'Free self-study courses covering technical clarity, audience awareness, and document structure.', 'BEGINNER', 'en', 'FREE', TRUE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'OFFICIAL_DOCUMENTATION'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://developers.google.com/tech-writing');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-3gpp', '3GPP Mobile Broadband & 5G System Standards', '3GPP', 'https://www.3gpp.org', 'REFERENCE', 'Official standards hub for 3GPP mobile communications and 5G architecture (TS 23.501).', 'ADVANCED', 'en', 'FREE', TRUE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'STANDARDS_BODY'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://www.3gpp.org');

INSERT INTO learning_resources (id, title, provider, url, resource_type, description, difficulty, language, access_type, is_free, source, status, verification_status, verification_method, source_authority)
SELECT 'res-v51-itu', 'International Telecommunication Union (ITU)', 'ITU', 'https://www.itu.int', 'REFERENCE', 'Global telecommunications and radiocommunication standards and spectrum management body.', 'INTERMEDIATE', 'en', 'FREE', TRUE, 'CURATED_V51', 'ACTIVE', 'UNVERIFIED', 'NONE', 'STANDARDS_BODY'
WHERE NOT EXISTS (SELECT 1 FROM learning_resources WHERE url = 'https://www.itu.int');

-- -----------------------------------------------------------------------------
-- 4. RESOURCE <-> SKILL MAPPINGS (17 links; PRIMARY relevance)
-- -----------------------------------------------------------------------------
INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-istqb', 'res-v51-istqb-ctfl', 'automated-testing', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-istqb-ctfl')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'automated-testing')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-istqb-ctfl' AND skill_id = 'automated-testing');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-playwright', 'res-v51-playwright-docs', 'automated-testing', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-playwright-docs')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'automated-testing')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-playwright-docs' AND skill_id = 'automated-testing');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-nist80086', 'res-v51-nist-800-86', 'digital-forensics', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-nist-800-86')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'digital-forensics')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-nist-800-86' AND skill_id = 'digital-forensics');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-nist80061r3', 'res-v51-nist-800-61r3', 'digital-forensics', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-nist-800-61r3')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'digital-forensics')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-nist-800-61r3' AND skill_id = 'digital-forensics');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-arduino', 'res-v51-arduino-docs', 'embedded-hardware-systems', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-arduino-docs')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'embedded-hardware-systems')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-arduino-docs' AND skill_id = 'embedded-hardware-systems');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-nistcsf2', 'res-v51-nist-csf2', 'it-governance', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-nist-csf2')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'it-governance')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-nist-csf2' AND skill_id = 'it-governance');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-cobit', 'res-v51-isaca-cobit', 'it-governance', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-isaca-cobit')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'it-governance')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-isaca-cobit' AND skill_id = 'it-governance');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-itil4', 'res-v51-itil4-peoplecert', 'it-service-management', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-itil4-peoplecert')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'it-service-management')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-itil4-peoplecert' AND skill_id = 'it-service-management');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-netacad', 'res-v51-cisco-netacad', 'networking-fundamentals', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-cisco-netacad')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'networking-fundamentals')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-cisco-netacad' AND skill_id = 'networking-fundamentals');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-ietf', 'res-v51-ietf-datatracker', 'networking-fundamentals', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-ietf-datatracker')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'networking-fundamentals')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-ietf-datatracker' AND skill_id = 'networking-fundamentals');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-adds', 'res-v51-mslearn-adds', 'operating-systems-admin', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-mslearn-adds')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'operating-systems-admin')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-mslearn-adds' AND skill_id = 'operating-systems-admin');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-redhat', 'res-v51-redhat-docs', 'operating-systems-admin', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-redhat-docs')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'operating-systems-admin')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-redhat-docs' AND skill_id = 'operating-systems-admin');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-ireb', 'res-v51-ireb-cpre', 'requirements-engineering', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-ireb-cpre')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'requirements-engineering')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-ireb-cpre' AND skill_id = 'requirements-engineering');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-ieee', 'res-v51-ieee-standards', 'requirements-engineering', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-ieee-standards')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'requirements-engineering')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-ieee-standards' AND skill_id = 'requirements-engineering');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-gtech', 'res-v51-google-techwriting', 'technical-documentation', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-google-techwriting')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'technical-documentation')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-google-techwriting' AND skill_id = 'technical-documentation');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-3gpp', 'res-v51-3gpp', 'telecom-systems', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-3gpp')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'telecom-systems')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-3gpp' AND skill_id = 'telecom-systems');

INSERT INTO learning_resource_skills (id, resource_id, skill_id, relevance)
SELECT 'lrs-v51-itu', 'res-v51-itu', 'telecom-systems', 'PRIMARY'
WHERE EXISTS (SELECT 1 FROM learning_resources WHERE id = 'res-v51-itu')
  AND EXISTS (SELECT 1 FROM skills WHERE id = 'telecom-systems')
  AND NOT EXISTS (SELECT 1 FROM learning_resource_skills WHERE resource_id = 'res-v51-itu' AND skill_id = 'telecom-systems');
