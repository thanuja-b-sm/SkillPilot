# SkillPilot — Occupational Knowledge Base ERD (Phase 1.7 Refined)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign`  
**Status:** Design diagram only (no schema or migration changes).

```mermaid
erDiagram
    okb_dataset_releases ||--o{ okb_raw_source_records : "archives every row"
    okb_dataset_releases ||--o{ okb_source_occupations : "canonicalizes"
    okb_dataset_releases ||--o{ okb_source_concepts : "canonicalizes"
    okb_dataset_releases ||--o{ okb_source_occ_concept_rels : "contains"
    okb_dataset_releases ||--o{ okb_source_concept_rels : "contains"
    okb_dataset_releases ||--o{ okb_source_riasec_profiles : "verbatim source"

    okb_raw_source_records }o--o| okb_source_occupations : "resolves to"
    okb_raw_source_records }o--o| okb_source_concepts : "resolves to"

    okb_source_occupations ||--o{ okb_source_occ_concept_rels : "has"
    okb_source_concepts ||--o{ okb_source_occ_concept_rels : "used by"
    okb_source_occupations ||--o| okb_source_riasec_profiles : "measured RIASEC"

    careers ||--o{ okb_occupation_mappings : "revisioned crosswalk"
    okb_source_occupations ||--o{ okb_occupation_mappings : "maps to"
    skills ||--o{ okb_skill_mappings : "revisioned crosswalk"
    okb_source_concepts ||--o{ okb_skill_mappings : "maps to"

    careers ||--o{ career_riasec_profiles : "curated profile"
    careers ||--o{ okb_career_publications : "publication lifecycle"

    okb_raw_source_records {
        varchar_64 id PK
        varchar_64 release_id FK
        varchar_255 external_id
        char_64 payload_sha256
        varchar_32 resolution_status
        varchar_64 canonical_entity_id
    }
    okb_source_occupations {
        varchar_64 id PK
        varchar_64 release_id FK "UQ(release_id, external_id)"
        varchar_255 external_id
        varchar_64 canonical_raw_id FK
        varchar_32 classification_code
    }
    okb_source_concepts {
        varchar_64 id PK
        varchar_64 release_id FK "UQ(release_id, external_id)"
        varchar_255 external_id
        varchar_24 concept_kind
        varchar_40 reuse_level
    }
    okb_source_riasec_profiles {
        varchar_64 id PK
        varchar_64 release_id FK
        varchar_64 source_occ_id FK
        decimal r_to_c_scores
    }
    okb_occupation_mappings {
        varchar_64 id PK
        varchar_128 mapping_key "UQ(mapping_key, revision_number)"
        int revision_number
        varchar_128 active_approved_key "UQ generated col"
        varchar_64 career_id FK
        varchar_64 source_occ_id FK
        varchar_32 review_status
    }
    okb_career_publications {
        varchar_64 id PK
        varchar_64 career_id FK
        int revision_number
        varchar_24 publication_status
        varchar_64 active_published_career "UQ generated col"
    }
    career_riasec_profiles {
        varchar_64 id PK
        varchar_64 career_id FK
        varchar_32 derivation_method
        json source_riasec_refs_json
        varchar_32 review_status
    }
```
