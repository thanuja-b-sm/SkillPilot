# Assessment and Matching Architecture

Last reviewed: 2026-12-27. Source of truth: implementation and migrations; recommendations are not implemented behavior.

## Runtime path

`GET /api/questionnaire` → active questions/options from `QuestionnaireService`; authenticated `POST /api/questionnaire/answers` validates question, option existence and option ownership, then upserts each answer by user/question and stores selected option IDs as JSON. `CareerDiscoveryService` builds `UserCareerEvidence`, evaluates each active career with `CareerMatchingEngineV5`, ranks the results, and persists a recommendation run/history. The route is implemented in `QuestionnaireController`, `QuestionnaireService`, `CareerDiscoveryService`, `CareerEvidenceService`, and `CareerMatchingEngineV5`.

The migration `V16__golden_development_dataset_reset.sql` seeds 12 active questions, 48 options and a separate `question_skill_mappings` table. V2–V7 also contain older question/data seeds. The runtime orientation algorithm is hardcoded against `opt-<question number>-<option number>` IDs in `CareerEvidenceService`; it does not query `question_skill_mappings` to turn answers into skill proficiency. The table is editable through admin APIs, but its mappings are not currently a matching input. The answer endpoint accepts a list of option IDs even where the seeded question type is `single`; it does not enforce one answer.

## Matching formula

For each active career, dimension calculators produce 0–100 scores. Default weights are skills 0.35, interest 0.20, orientation 0.15, experience 0.15 and education 0.15. If an admin matching configuration exists, its weights replace these defaults. Only dimensions marked as having evidence participate:

`fit = round(sum(score_i × weight_i for evidenced dimensions) / sum(weight_i for evidenced dimensions))`, clamped to `[0,100]`.

An excluded preference sets `isExcluded`; excluded items sort after non-excluded results. The rank tie-break order is fit descending, confidence (`HIGH`, `MEDIUM`, `LOW`, then insufficient) descending, interest score descending, then career ID ascending. Recommendation labels use 80/65/50 thresholds for strong/good/possible; below 50 is low. Recommendation eligibility is score ≥50 and not excluded. This is a deterministic heuristic, not a calibrated probability.

### Dimension calculations

- **Skill fit:** for assessed required skills only, `100 × Σ(min(current, required) × essentialMultiplier) / Σ(required × essentialMultiplier)`, where essential multiplier is 1.25. Null proficiency is omitted from demonstrated fit but reduces coverage; explicit 0 is assessed negative evidence. Levels are clamped 0–5, required levels 1–5. Skill coverage is assessed requirement count / total requirement count.
- **Interest:** explicit preference is 100 for `INTERESTED`, 60 for `MAYBE`, otherwise 50. A domain substring match against career category/title gives 100; no match gives 30. When both sources exist: `0.60 × preference + 0.40 × domain`. `NOT_FOR_ME`/excluded prevents recommendation.
- **Orientation:** each selected option ID maps to one or more work dimensions in a static map. For each dimension, `min(100, mapped option hits / number of relevant question IDs × 100)`. Scores are rounded to one decimal. Career alignment compares each user dimension with career expected score: 100% ratio if user ≥ expected, else `max(0, 1 - (expected-user)/100) × 100`, weighted by the career profile's importance values. No career profile yields a neutral 50 when user orientation exists.
- **Experience:** role relevance is 100 for substring title/typical-role match; otherwise the best mapped transferable-role relevance, 75 for exact industry/category, or 40 general. Years score: relevant years 100 at ≥5, 85 at ≥3, 70 at ≥1, else 0; total years 80/65/50 at the same cutoffs and 30 at zero. `max(relevantYearsScore,totalYearsScore)` combines with role score at 35/65 respectively.
- **Education:** baseline 55 for any recorded education. A fuzzy substring major match uses its profile relevance score ×100 (default 80 if absent); degree modifier adds 10 doctorate, 8 master, 5 bachelor, or 2 associate/bootcamp/diploma; cap 100. Missing education is excluded from fit.
- **Confidence:** independently accumulates the same default dimension weights, with skill contribution scaled by assessed skill coverage. High requires ≥4 dimensions, coverage ≥65 and either ≥50% skill coverage or orientation evidence. Medium requires ≥2 dimensions and coverage ≥40. Below 15 or no dimensions is insufficient; otherwise low. Confidence does not change fit.

## Assessment signal limitations

Answers persist as selections but no assessment-wide numeric score is stored. Static option mappings count selected options as positive orientation hits; there is no negative answer, reverse scoring, answer weight, psychometric reliability, or respondent normalization. The orientation dimension denominator is question count while the numerator is option-hit count, and multi-select submissions can inflate it up to the 100 cap. The question text, static mapping and seeded IDs can drift independently. `question_skill_mappings` is not read by `CareerEvidenceService`; changing it does not alter matching. The 12 questions are IT-domain-heavy, so suitability for broader occupations is not established.

## Existing tests and risks

`CareerMatchingEngineV5Test`, calculators' tests, `CareerDiscoveryServiceTest`, `CareerEvidenceServiceTest`, `QuestionnaireServiceTest` and frontend contract tests cover deterministic examples and API contracts. They do not establish predictive validity or that all seeded option IDs remain synchronized. Required next validation: seeded question-to-option-to-orientation audit, single-answer cardinality tests, missing/retired ID checks, and user-level outcome review with consented data.

## Related source files

- `backend/src/main/java/com/skillpilot/service/matching/CareerMatchingEngineV5.java`
- `backend/src/main/java/com/skillpilot/service/matching/SkillFitCalculator.java`
- `backend/src/main/java/com/skillpilot/service/matching/InterestAlignmentCalculator.java`
- `backend/src/main/java/com/skillpilot/service/matching/OrientationFitCalculator.java`
- `backend/src/main/java/com/skillpilot/service/matching/ExperienceRelevanceCalculator.java`
- `backend/src/main/java/com/skillpilot/service/matching/EducationAlignmentCalculator.java`
- `backend/src/main/java/com/skillpilot/service/matching/ConfidenceCalculator.java`
- `backend/src/main/java/com/skillpilot/service/QuestionnaireService.java`
- `backend/src/main/java/com/skillpilot/service/CareerEvidenceService.java`
- `backend/src/main/java/com/skillpilot/service/CareerDiscoveryService.java`
- `backend/src/main/resources/db/migration/V16__golden_development_dataset_reset.sql`
