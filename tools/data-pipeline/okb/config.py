"""Configuration and paths for SkillPilot OKB extractors."""

from __future__ import annotations

import csv
from pathlib import Path

# Support ESCO CSV fields exceeding Python's default 131,072-byte limit.
csv.field_size_limit(2**31 - 1)

EXTRACTOR_VERSION = "1.0.0"

REPO_ROOT = Path(__file__).resolve().parents[3]
LOCAL_DATA_DIR = REPO_ROOT / "local-data"

ESCO_RAW_DIR = LOCAL_DATA_DIR / "01_raw" / "esco" / "v1.2.1"
ESCO_EXTRACTED_DIR = LOCAL_DATA_DIR / "02_extracted" / "esco" / "v1.2.1" / "classification_en"
ESCO_OUTPUT_DIR = LOCAL_DATA_DIR / "05_import_ready" / "esco" / "v1.2.1"
ESCO_SOURCE_MANIFEST = LOCAL_DATA_DIR / "manifests" / "esco_v1_2_1_manifest.json"

ONET_RAW_DIR = LOCAL_DATA_DIR / "01_raw" / "onet"
ONET_OUTPUT_DIR = LOCAL_DATA_DIR / "05_import_ready" / "onet" / "31.1"
ONET_SOURCE_MANIFEST = LOCAL_DATA_DIR / "manifests" / "onet_31_1_manifest.json"

ESCO_VERSION = "1.2.1"
ONET_VERSION = "31.1"

ESCO_REQUIRED_FILES = (
    "occupations_en.csv",
    "skills_en.csv",
    "occupationSkillRelations_en.csv",
    "skillSkillRelations_en.csv",
    "broaderRelationsOccPillar_en.csv",
    "broaderRelationsSkillPillar_en.csv",
    "digitalSkillsCollection_en.csv",
    "ISCOGroups_en.csv",
)

ONET_REQUIRED_FILES = (
    "occupation_data.csv",
    "job_titles.csv",
    "job_zones.csv",
    "essential_skills.csv",
    "knowledge.csv",
    "abilities.csv",
    "work_activities.csv",
    "work_context.csv",
    "software_skills.csv",
    "career_interest_types.csv",
)

RIASEC_ELEMENT_MAP = {
    "1.B.1.a": "r_score",
    "1.B.1.b": "i_score",
    "1.B.1.c": "a_score",
    "1.B.1.d": "s_score",
    "1.B.1.e": "e_score",
    "1.B.1.f": "c_score",
}
