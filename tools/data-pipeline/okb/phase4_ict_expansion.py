"""
Deterministic, idempotent Phase 4 bounded ICT catalogue expansion builder.

- Reuses verified local-data/01_raw/onet/ files (O*NET 31.1, CC BY 4.0).
- Preserves all 12 existing SkillPilot careers untouched.
- Produces 26 NEW high-value ICT career candidates strictly as PENDING_REVIEW
  (preserving the original 15 candidate identities unchanged).
- Normalizes O*NET 1-7 RIASEC scores to 0-100 separately while preserving raw values & source scale.
- Preserves O*NET source skill Importance (IM) and Level (LV) separately with
  skillpilot_required_level=None (never invents proficiency requirements or essentiality).
- Writes output strictly inside git-excluded local-data/05_import_ready/phase4_expansion/.
"""

from __future__ import annotations

import csv
import hashlib
import json
from pathlib import Path
from typing import Dict, List

REPO_ROOT = Path(__file__).resolve().parents[3]
RAW_ONET_DIR = REPO_ROOT / "local-data" / "01_raw" / "onet"
OUT_DIR = REPO_ROOT / "local-data" / "05_import_ready" / "phase4_expansion"

# 26 non-overlapping ICT occupation candidates from verified O*NET 31.1 (original 15 preserved + 11 distinct ICT roles).
# Catch-all buckets (15-1299.00, 15-2099.00) and non-core roles remain explicitly excluded.
EXPANSION_CANDIDATES: List[tuple[str, str, str]] = [
    # Original 15 candidates (preserved verbatim for existing admin review decisions)
    ("15-1211.00", "computer-systems-analyst", "Systems & Architecture"),
    ("15-1221.00", "computer-information-research-scientist", "AI & Research"),
    ("15-1231.00", "computer-network-support-specialist", "Networks & Support"),
    ("15-1232.00", "computer-user-support-specialist", "IT Support & Operations"),
    ("15-1241.00", "computer-network-architect", "Networks & Infrastructure"),
    ("15-1242.00", "database-administrator", "Data & Databases"),
    ("15-1243.00", "database-architect", "Data & Databases"),
    ("15-1243.01", "data-warehousing-specialist", "Data & Databases"),
    ("15-1244.00", "network-systems-administrator", "Networks & Infrastructure"),
    ("15-1253.00", "software-qa-analyst-tester", "Quality Assurance"),
    ("15-1299.04", "penetration-tester", "Cybersecurity"),
    ("15-1299.05", "information-security-engineer", "Cybersecurity"),
    ("15-1299.06", "digital-forensics-analyst", "Cybersecurity"),
    ("15-1299.08", "computer-systems-architect", "Systems & Architecture"),
    ("15-1299.09", "it-project-manager", "IT Management & Delivery"),
    # Additional 11 credible ICT specializations (verified O*NET 31.1 with complete 6/6 RIASEC)
    ("11-3021.00", "it-systems-manager", "IT Management & Delivery"),
    ("15-1211.01", "health-informatics-specialist", "Applied Informatics"),
    ("15-1241.01", "telecommunications-engineer", "Networks & Infrastructure"),
    ("15-1251.00", "computer-programmer", "Software Engineering"),
    ("15-1254.00", "web-developer", "Web & Frontend"),
    ("15-1299.01", "web-administrator", "IT Support & Operations"),
    ("15-1299.02", "gis-technologist", "Applied Informatics"),
    ("15-1299.07", "blockchain-engineer", "Distributed Systems"),
    ("15-1255.01", "video-game-designer", "Interactive & Design"),
    ("17-2061.00", "computer-hardware-engineer", "Systems & Architecture"),
    ("27-3042.00", "technical-writer", "Product & Documentation"),
]

REJECTED_OR_OUT_OF_SCOPE = [
    ("15-1299.00", "Catch-all bucket 'Computer Occupations, All Other' (no RIASEC profile)"),
    ("15-2099.00", "Catch-all bucket 'Mathematical Science Occupations, All Other' (no RIASEC profile)"),
    ("15-1299.03", "Non-core ICT: Document Management Specialists"),
    ("15-2051.02", "Domain niche: Clinical Data Managers"),
    ("15-2099.01", "Life-sciences niche: Bioinformatics Technicians"),
]

RIASEC_MAP = {
    "Realistic": "R",
    "Investigative": "I",
    "Artistic": "A",
    "Social": "S",
    "Enterprising": "E",
    "Conventional": "C",
}


def norm_onet_1_7(val: float) -> float:
    return round(max(0.0, min(100.0, ((val - 1.0) / 6.0) * 100.0)), 2)


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest().upper()


def build_expansion() -> dict:
    occ_path = RAW_ONET_DIR / "occupation_data.csv"
    riasec_path = RAW_ONET_DIR / "career_interest_types.csv"
    skills_path = RAW_ONET_DIR / "essential_skills.csv"

    target_codes = {code for code, _, _ in EXPANSION_CANDIDATES}

    # 1. Occupation metadata
    occ_by_code: Dict[str, dict] = {}
    with occ_path.open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            code = row["O*NET-SOC Code"].strip()
            if code in target_codes:
                occ_by_code[code] = {
                    "title": row["Title"].strip(),
                    "description": row["Description"].strip(),
                }

    # 2. Raw & normalized RIASEC profiles (Scale ID = OI, 1.00-7.00)
    riasec_by_code: Dict[str, Dict[str, dict]] = {}
    with riasec_path.open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            code = row["O*NET-SOC Code"].strip()
            if code not in target_codes or row["Scale ID"].strip() != "OI":
                continue
            dim = RIASEC_MAP.get(row["Element Name"].strip())
            if not dim:
                continue
            try:
                raw_val = float(row["Data Value"].strip())
            except ValueError:
                continue
            riasec_by_code.setdefault(code, {})[dim] = {
                "raw": round(raw_val, 2),
                "normalized_0_100": norm_onet_1_7(raw_val),
                "date": row["Date"].strip(),
                "domain_source": row["Domain Source"].strip(),
            }

    # 3. Source skills (Importance IM + Level LV preserved separately; required_level stays None!)
    skills_by_code: Dict[str, Dict[str, dict]] = {}
    unique_source_skills: Dict[str, str] = {}
    with skills_path.open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            code = row["O*NET-SOC Code"].strip()
            if code not in target_codes:
                continue
            if row.get("Recommend Suppress", "").strip().upper() == "Y":
                continue
            el_id = row["Element ID"].strip()
            el_name = row["Element Name"].strip()
            scale = row["Scale ID"].strip()
            if scale not in ("IM", "LV"):
                continue
            try:
                val = round(float(row["Data Value"].strip()), 2)
            except ValueError:
                continue
            unique_source_skills[el_id] = el_name
            entry = skills_by_code.setdefault(code, {}).setdefault(el_id, {
                "source_element_id": el_id,
                "source_label": el_name,
                "onet_importance_im": None,
                "onet_level_lv": None,
                "skillpilot_required_level": None,
                "skillpilot_is_essential": None,
                "review_status": "PENDING_REVIEW",
                "mapping_confidence": "SOURCE_UNMAPPED",
            })
            if scale == "IM":
                entry["onet_importance_im"] = val
            else:
                entry["onet_level_lv"] = val

    candidates = []
    total_skill_rels = 0
    riasec_complete = 0
    missing_codes = []

    for code, slug, category in EXPANSION_CANDIDATES:
        meta = occ_by_code.get(code)
        if not meta:
            missing_codes.append(code)
            continue
        riasec = riasec_by_code.get(code, {})
        if len(riasec) == 6:
            riasec_complete += 1
        sk_list = sorted(skills_by_code.get(code, {}).values(), key=lambda x: x["source_element_id"])
        total_skill_rels += len(sk_list)
        candidates.append({
            "canonical_career_id": slug,
            "onet_soc_code": code,
            "title": meta["title"],
            "category": category,
            "description": meta["description"],
            "source_provider": "ONET",
            "source_release": "31.1",
            "source_scale_riasec": "ONET_1_7",
            "review_status": "PENDING_REVIEW",
            "riasec_raw_1_7": {k: riasec[k]["raw"] for k in sorted(riasec)},
            "riasec_normalized_0_100": {k: riasec[k]["normalized_0_100"] for k in sorted(riasec)},
            "riasec_dimensions_present": len(riasec),
            "source_skills_count": len(sk_list),
            "source_skills": sk_list,
        })

    bundle = {
        "schema_version": "phase4-ict-expansion-v1.0",
        "source_release": "O*NET 31.1 (December 2026 Release)",
        "license": "CC BY 4.0",
        "attribution": "O*NET 31.1 Database, USDOL/ETA. Used under CC BY 4.0.",
        "publication_status": "PENDING_REVIEW",
        "summary": {
            "existing_active_careers_preserved": 12,
            "new_career_candidates": len(candidates),
            "missing_source_codes": missing_codes,
            "riasec_profiles_complete_6_of_6": riasec_complete,
            "riasec_profiles_pending_review": len(candidates),
            "unique_onet_source_skills": len(unique_source_skills),
            "career_skill_candidate_links": total_skill_rels,
            "auto_published_count": 0,
            "rejected_or_out_of_scope_count": len(REJECTED_OR_OUT_OF_SCOPE),
        },
        "rejected_or_out_of_scope": [
            {"onet_soc_code": c, "reason": r} for c, r in REJECTED_OR_OUT_OF_SCOPE
        ],
        "candidates": candidates,
    }

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    out_path = OUT_DIR / "ict_expansion_candidates_v1.json"
    out_path.write_text(json.dumps(bundle, indent=2, sort_keys=False), encoding="utf-8")
    bundle["output_file"] = str(out_path).replace("\\", "/")
    bundle["output_sha256"] = sha256_file(out_path)
    return bundle


if __name__ == "__main__":
    result = build_expansion()
    print(json.dumps(result["summary"], indent=2))
    print("OUTPUT_FILE:", result["output_file"])
    print("OUTPUT_SHA256:", result["output_sha256"])
