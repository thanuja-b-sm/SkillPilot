# SkillPilot — Career Guidance Redesign Research Report & Source Bibliography (Phase 1)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (from `main` at `685254bcc5e61d6a7cefc1d7f629698d9ecea49c`)  
**Status:** Phase 1 research & specification complete — **zero application code, schema, migration, or UI changes**.

---

## 1. Key Findings & License Verification

| Foundation | Verified Version / Edition | License & Redistribution | Suitability for SkillPilot |
|---|---|---|---|
| **O*NET Interest Profiler Short Form (60 items)** | 60-item RIASEC Short Form (USDOL/ETA) | **CC BY-ND 4.0** for verbatim copy without modification; **O*NET Tools Developer License** required for modifications/translations | Adopt **verbatim** under CC BY-ND 4.0 with full attribution, OR apply for Developer License before translating/customizing. |
| **O*NET Content Model & Database** | **O*NET 31.1** (and 30.x/31.x series) | **CC BY 4.0** (free to copy, adapt, redistribute with attribution & modification notice) | Primary occupational profile, taxonomy, RIASEC codes, skills (`IM`/`LV`), knowledge, abilities, and work context. |
| **ESCO Classification** | **ESCO v1.2 / v1.2.1** (European Commission) | **CC BY 4.0** (classification data); EUPL 1.2 / Apache 2.0 (API code) | Strong complementary ICT skill vocabulary with essential/optional flags; available as CSV, JSON-LD, RDF/TTL, and REST API. |
| **AERA/APA/NCME Standards** | *Standards for Educational and Psychological Testing* (2014) | Copyrighted professional standard (reference principles only) | Guides validity evidence, reliability, fairness, and avoiding unsupported psychometric claims. |
| **ISO 10667:2020** | Part 1 (Client) & Part 2 (Service Provider), **2020 edition** | Copyrighted ISO standard (reference principles only) | Guides informed consent, transparency, participant data protection, and competence in assessment delivery. |
| **MCDA & AHP** | Weighted-sum MCDA + Saaty AHP | Open methodological literature | Transparent scoring and structured expert weight elicitation (`CR < 0.10`) without black-box ML. |
| **IR Ranking Evaluation** | `Precision@K`, `Recall@K`, `NDCG@K` | Open methodological literature | Quantitative comparison of V5 vs. redesigned dual model against expert-ranked benchmark personas. |

**Important verification note:** Neither O*NET nor ESCO nor ISO 10667 ships a turnkey university career-matching algorithm. The **Dual Model (Career Suitability + Current Career Readiness)** is a SkillPilot `[DESIGN]` decision informed by these standards and instruments.

---

## 2. Source Bibliography

1. **O*NET Career Exploration Tools License** — National Center for O*NET Development / USDOL/ETA.  
   URL: https://www.onetcenter.org/license_tools.html  
   Notes: Governs **CC BY-ND 4.0** verbatim use and **O*NET Tools Developer License** for modifications/integrations of the Interest Profiler.
2. **O*NET Interest Profiler Short Form (60 items) & Manuals** — National Center for O*NET Development / USDOL/ETA.  
   URL: https://www.onetcenter.org/IP.html  
   Notes: Manuals generally licensed under **CC BY 4.0**; 60-item instrument uses Career Exploration Tools license.
3. **O*NET Database License & Content Model** — National Center for O*NET Development / USDOL/ETA (`O*NET 31.1`).  
   URL: https://www.onetcenter.org/license_db.html  
   Notes: Licensed under **CC BY 4.0** with version attribution and modification disclosure requirements.
4. **ESCO Portal (European Skills, Competences, Qualifications and Occupations)** — European Commission (`v1.2` / `v1.2.1`).  
   URL: https://esco.ec.europa.eu  
   Notes: CSV, RDF, TTL, ODS, XML, JSON-LD downloads and Web-Service / Local API; classification data under **CC BY 4.0**.
5. **ISO 10667-1:2020 & ISO 10667-2:2020** — *Assessment service delivery — Procedures and methods to assess people in work and organizational settings* — International Organization for Standardization (ISO/TC 260, 2020).  
   URL: https://www.iso.org/standard/75267.html *(Part 1)* / https://www.iso.org/standard/75268.html *(Part 2)*  
   Notes: International standard for evidence-based, fair, privacy-respecting assessment delivery.
6. **AERA, APA, & NCME (2014)** — *Standards for Educational and Psychological Testing*. American Educational Research Association.  
   URL: https://www.testingstandards.net/  
   Notes: Authoritative framework for validity, reliability, fairness, and responsible test interpretation.
7. **Holland, J. L. (1997)** — *Making Vocational Choices: A Theory of Vocational Personalities and Work Environments* (3rd ed.). Psychological Assessment Resources.  
   Notes: Foundational RIASEC interest theory.
8. **Saaty, T. L. (1980)** — *The Analytic Hierarchy Process*. McGraw-Hill.  
   Notes: Pairwise-comparison expert weight elicitation and consistency ratio (`CR < 0.10`).
9. **Järvelin, K., & Kekäläinen, J. (2002)** — *Cumulated gain-based evaluation of IR techniques*. ACM Transactions on Information Systems, 20(4), 422–446.  
   Notes: Authoritative definition of `NDCG@K` ranking evaluation.

---

## 3. Summary of Phase 1 Deliverables

1. [CAREER_GUIDANCE_METHODOLOGY.md](../methodology/CAREER_GUIDANCE_METHODOLOGY.md)
2. [ASSESSMENT_DESIGN.md](../methodology/ASSESSMENT_DESIGN.md)
3. [OCCUPATIONAL_KNOWLEDGE_BASE.md](../methodology/OCCUPATIONAL_KNOWLEDGE_BASE.md)
4. [MATCHING_MODEL_DESIGN.md](../methodology/MATCHING_MODEL_DESIGN.md)
5. [VALIDATION_FRAMEWORK.md](../methodology/VALIDATION_FRAMEWORK.md)
6. [CAREER_GUIDANCE_REDESIGN.md](../architecture/CAREER_GUIDANCE_REDESIGN.md)
7. `docs/audit/CAREER_GUIDANCE_REDESIGN_RESEARCH_REPORT.md` *(this report)*

---

## 4. Major Unresolved Decisions & Risks

1. **O*NET IP SF-60 licensing choice:** Adopt verbatim (**CC BY-ND 4.0**) vs. request **O*NET Tools Developer License** for any wording customization or Sinhala/Tamil translation.
2. **O*NET `0–7` Level → SkillPilot `0–5` rubric mapping:** Must be formally authored and reviewed by ICT lecturers before automated ingestion.
3. **RIASEC similarity metric:** Evaluate cosine similarity vs. Euclidean distance vs. rank-order correlation on Phase 2 benchmark personas.
4. **AHP weight elicitation:** Assemble ≥ 3 ICT lecturers / career advisors and verify `CR < 0.10` before freezing initial weights.
5. **ESCO reactivation scope:** Confirm `v1.2` vs. `v1.2.1` and build a reviewed importer (never flip historical V26 `ESCO` status alone).
6. **Ethical review for fairness audits:** Decide whether optional anonymized demographic data will ever be collected for fairness testing.

---

## 5. Safety & Git Confirmation

- **Branch:** `feat/career-guidance-redesign` (created from `main` at `685254b`).
- **Zero application code, database schema, Flyway migration, V5, or UI files modified.**
- **Zero commits, pushes, merges, or deployments performed.**
- Prior untracked `docs/audit/CURRENT_CAREER_RECOMMENDATION_METHODOLOGY_AUDIT.md` preserved intact.
