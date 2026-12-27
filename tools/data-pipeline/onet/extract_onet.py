#!/usr/bin/env python3
"""
Deterministic O*NET 31.1 extraction, normalization, and validation pipeline for SkillPilot.

- Reads ONLY from local-data/01_raw/ (never modifies original files).
- Validates headers, O*NET-SOC codes, duplicates, and missing required fields.
- Preserves Importance (IM) vs Level (LV) scales, Recommend Suppress, Not Relevant,
  Hot Technology, In Demand, Task Type, Job Zone, and Relatedness Tier.
- Outputs deterministic artifacts under local-data/03_working, 04_validated, 05_import_ready,
  and manifests/ with full SHA-256 provenance and CC BY 4.0 license metadata.
"""

from __future__ import annotations

import csv
import hashlib
import json
import re
from pathlib import Path
from typing import Any

import openpyxl

SOC_REGEX = re.compile(r"^\d{2}-\d{4}\.\d{2}$")

LICENSE_METADATA = {
    "release": "O*NET 31.1 (December 2026 Release)",
    "license": "CC BY 4.0",
    "license_url": "https://www.onetcenter.org/license_db.html",
    "attribution": (
        "O*NET 31.1 Database, U.S. Department of Labor, Employment and Training Administration "
        "(USDOL/ETA). Used under Creative Commons Attribution 4.0 International (CC BY 4.0)."
    ),
}

# Selected O*NET 31.1 CSVs and their required headers
REQUIRED_HEADERS: dict[str, list[str]] = {
    "occupation_data.csv": ["O*NET-SOC Code", "Title", "Description"],
    "job_titles.csv": ["O*NET-SOC Code", "Title", "Job Title", "Short Title", "Source(s)"],
    "essential_skills.csv": [
        "O*NET-SOC Code", "Title", "Element ID", "Element Name",
        "Scale ID", "Scale Name", "Data Value", "Recommend Suppress", "Not Relevant",
    ],
    "knowledge.csv": [
        "O*NET-SOC Code", "Title", "Element ID", "Element Name",
        "Scale ID", "Scale Name", "Data Value", "Recommend Suppress", "Not Relevant",
    ],
    "abilities.csv": [
        "O*NET-SOC Code", "Title", "Element ID", "Element Name",
        "Scale ID", "Scale Name", "Data Value", "Recommend Suppress", "Not Relevant",
    ],
    "work_activities.csv": [
        "O*NET-SOC Code", "Title", "Element ID", "Element Name",
        "Scale ID", "Scale Name", "Data Value", "Recommend Suppress", "Not Relevant",
    ],
    "software_skills.csv": [
        "O*NET-SOC Code", "Title", "Workplace Example", "Element ID",
        "Element Name", "Hot Technology", "In Demand",
    ],
    "task_statements.csv": ["O*NET-SOC Code", "Title", "Task ID", "Task", "Task Type"],
    "job_zones.csv": ["O*NET-SOC Code", "Title", "Job Zone"],
    "related_occupations.csv": [
        "O*NET-SOC Code", "Title", "Related O*NET-SOC Code", "Related Title", "Relatedness Tier",
    ],
}

# Evidence-based career crosswalk proposal for all 12 SkillPilot careers
# (10 PRIMARY_DEMO + 2 RETAINED_OUT_OF_SCOPE). Ambiguous/multi-code roles remain explicit.
CAREER_MAPPINGS: list[dict[str, Any]] = [
    {
        "career_id": "software-engineer",
        "career_title": "Software Engineer",
        "demo_scope": "PRIMARY_DEMO",
        "onet_codes": ["15-1252.00"],
        "mapping_type": "EXACT_SINGLE",
        "confidence": "HIGH",
        "review_status": "VERIFIED_AGAINST_31_1",
        "rationale": "Direct match to O*NET 31.1 15-1252.00 (Software Developers).",
    },
    {
        "career_id": "backend-developer",
        "career_title": "Backend Developer",
        "demo_scope": "PRIMARY_DEMO",
        "onet_codes": ["15-1252.00"],
        "mapping_type": "MANY_TO_ONE_SPECIALIZATION",
        "confidence": "MEDIUM",
        "review_status": "PENDING_REVIEW",
        "rationale": (
            "O*NET 31.1 has no standalone Backend Developer code; shares 15-1252.00 "
            "(Software Developers) as a specialization. Explicitly flagged as shared code."
        ),
    },
    {
        "career_id": "frontend-developer",
        "career_title": "Frontend Developer",
        "demo_scope": "PRIMARY_DEMO",
        "onet_codes": ["15-1254.00"],
        "mapping_type": "SPECIALIZATION_SINGLE",
        "confidence": "MEDIUM",
        "review_status": "VERIFIED_AGAINST_31_1",
        "rationale": "Maps closely to 15-1254.00 (Web Developers); separated from Cloud/DevOps.",
    },
    {
        "career_id": "data-analyst",
        "career_title": "Data Analyst",
        "demo_scope": "PRIMARY_DEMO",
        "onet_codes": ["15-2051.01", "15-2041.00"],
        "mapping_type": "ONE_TO_MANY",
        "confidence": "MEDIUM",
        "review_status": "PENDING_REVIEW",
        "rationale": (
            "O*NET 31.1 has no standalone Data Analyst code; spans Business Intelligence "
            "Analysts (15-2051.01) and Statisticians (15-2041.00). Requires review."
        ),
    },
    {
        "career_id": "data-scientist",
        "career_title": "Data Scientist",
        "demo_scope": "PRIMARY_DEMO",
        "onet_codes": ["15-2051.00"],
        "mapping_type": "EXACT_SINGLE",
        "confidence": "HIGH",
        "review_status": "VERIFIED_AGAINST_31_1",
        "rationale": "Direct match to O*NET 31.1 15-2051.00 (Data Scientists).",
    },
    {
        "career_id": "data-engineer",
        "career_title": "Data Engineer",
        "demo_scope": "PRIMARY_DEMO",
        "onet_codes": ["15-1243.00", "15-1243.01"],
        "mapping_type": "ONE_TO_MANY",
        "confidence": "MEDIUM",
        "review_status": "PENDING_REVIEW",
        "rationale": (
            "Spans Database Architects (15-1243.00) and Data Warehousing Specialists "
            "(15-1243.01) in O*NET 31.1."
        ),
    },
    {
        "career_id": "machine-learning-engineer",
        "career_title": "Machine Learning Engineer",
        "demo_scope": "PRIMARY_DEMO",
        "onet_codes": ["15-1221.00", "15-2051.00"],
        "mapping_type": "ONE_TO_MANY",
        "confidence": "LOW",
        "review_status": "REQUIRES_CORRECTION_FROM_V26",
        "rationale": (
            "CRITICAL FIX: V26 erroneously mapped MLE to 15-2099.01 (Bioinformatics Technicians). "
            "O*NET 31.1 has no standalone MLE code; nearest occupations are 15-1221.00 "
            "(Computer and Information Research Scientists) and 15-2051.00 (Data Scientists)."
        ),
    },
    {
        "career_id": "cloud-devops-engineer",
        "career_title": "Cloud / DevOps Engineer",
        "demo_scope": "PRIMARY_DEMO",
        "onet_codes": ["15-1299.08", "15-1244.00"],
        "mapping_type": "ONE_TO_MANY",
        "confidence": "MEDIUM",
        "review_status": "REQUIRES_CORRECTION_FROM_V26",
        "rationale": (
            "CRITICAL FIX: V26 erroneously mapped Cloud/DevOps to 15-1254.00 (Web Developers). "
            "Nearest O*NET 31.1 codes are 15-1299.08 (Computer Systems Engineers/Architects) "
            "and 15-1244.00 (Network and Computer Systems Administrators)."
        ),
    },
    {
        "career_id": "cybersecurity-analyst",
        "career_title": "Cybersecurity Analyst",
        "demo_scope": "PRIMARY_DEMO",
        "onet_codes": ["15-1212.00"],
        "mapping_type": "EXACT_SINGLE",
        "confidence": "HIGH",
        "review_status": "VERIFIED_AGAINST_31_1",
        "rationale": "Direct match to O*NET 31.1 15-1212.00 (Information Security Analysts).",
    },
    {
        "career_id": "ai-solutions-engineer",
        "career_title": "AI Solutions Engineer",
        "demo_scope": "PRIMARY_DEMO",
        "onet_codes": ["15-1221.00", "15-1252.00"],
        "mapping_type": "ONE_TO_MANY",
        "confidence": "LOW",
        "review_status": "PENDING_REVIEW",
        "rationale": (
            "Emerging composite role with no standalone O*NET 31.1 code; spans "
            "Computer and Information Research Scientists (15-1221.00) and Software Developers (15-1252.00)."
        ),
    },
    {
        "career_id": "ui-ux-designer",
        "career_title": "UI/UX Designer",
        "demo_scope": "RETAINED_OUT_OF_SCOPE",
        "onet_codes": ["15-1255.00"],
        "mapping_type": "EXACT_SINGLE",
        "confidence": "HIGH",
        "review_status": "VERIFIED_AGAINST_31_1",
        "rationale": "Direct match to O*NET 31.1 15-1255.00 (Web and Digital Interface Designers). Retained outside primary demo scope.",
    },
    {
        "career_id": "bi-analyst",
        "career_title": "Business Intelligence Analyst",
        "demo_scope": "RETAINED_OUT_OF_SCOPE",
        "onet_codes": ["15-2051.01"],
        "mapping_type": "EXACT_SINGLE",
        "confidence": "HIGH",
        "review_status": "VERIFIED_AGAINST_31_1",
        "rationale": "Direct match to O*NET 31.1 15-2051.01 (Business Intelligence Analysts). Retained outside primary demo scope.",
    },
]


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest().upper()


def is_valid_soc(code: str) -> bool:
    return bool(SOC_REGEX.match((code or "").strip()))


def validate_headers(path: Path, expected: list[str]) -> list[str]:
    with path.open(encoding="utf-8-sig", newline="") as f:
        reader = csv.reader(f)
        actual = next(reader, [])
    missing = [col for col in expected if col not in actual]
    if missing:
        raise ValueError(f"{path.name}: missing required columns {missing}")
    return actual


def load_bls_crosswalk(path: Path) -> dict[str, list[dict[str, str]]]:
    wb = openpyxl.load_workbook(path, read_only=True, data_only=True)
    ws = wb["Crosswalk"]
    rows = list(ws.iter_rows(values_only=True))
    wb.close()

    header_idx = None
    for i, r in enumerate(rows[:15]):
        vals = [str(c).strip() if c is not None else "" for c in r]
        if any("O*NET-SOC" in v for v in vals) and any("NEM" in v or "Matrix" in v for v in vals):
            header_idx = i
            break
    if header_idx is None:
        return {}

    headers = [str(c).strip() if c is not None else "" for c in rows[header_idx]]
    mapping: dict[str, list[dict[str, str]]] = {}
    for r in rows[header_idx + 1:]:
        if not r or r[0] is None:
            continue
        onet_code = str(r[0]).strip()
        if not is_valid_soc(onet_code):
            continue
        entry: dict[str, str] = {}
        for idx, h in enumerate(headers):
            if idx < len(r) and r[idx] is not None:
                entry[h] = str(r[idx]).strip()
        mapping.setdefault(onet_code, []).append(entry)
    return mapping


def run_pipeline(repo_root: Path) -> dict[str, Any]:
    raw_onet = repo_root / "local-data" / "01_raw" / "onet"
    raw_cw = repo_root / "local-data" / "01_raw" / "bls" / "crosswalks" / "nem-onet-to-soc-crosswalk.xlsx"
    working_dir = repo_root / "local-data" / "03_working" / "onet"
    validated_dir = repo_root / "local-data" / "04_validated" / "onet"
    import_ready_dir = repo_root / "local-data" / "05_import_ready" / "onet"
    manifests_dir = repo_root / "local-data" / "manifests"

    for d in (working_dir, validated_dir, import_ready_dir, manifests_dir):
        d.mkdir(parents=True, exist_ok=True)

    # 1. Verify headers & hash inputs
    input_checksums: dict[str, dict[str, Any]] = {}
    for filename, expected_cols in REQUIRED_HEADERS.items():
        fpath = raw_onet / filename
        if not fpath.exists():
            raise FileNotFoundError(f"Required O*NET 31.1 file missing: {fpath}")
        validate_headers(fpath, expected_cols)
        input_checksums[filename] = {"bytes": fpath.stat().st_size, "sha256": sha256_file(fpath)}

    cw_map = load_bls_crosswalk(raw_cw) if raw_cw.exists() else {}
    if raw_cw.exists():
        input_checksums[raw_cw.name] = {"bytes": raw_cw.stat().st_size, "sha256": sha256_file(raw_cw)}

    # 2. Target unique O*NET-SOC codes for the 12 careers
    target_codes = sorted({code for m in CAREER_MAPPINGS for code in m["onet_codes"]})
    target_set = set(target_codes)

    # 3. Extract occupations (with dedupe & SOC validation)
    occupations: dict[str, dict[str, str]] = {}
    rejected_occ = 0
    duplicate_occ = 0
    with (raw_onet / "occupation_data.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            code = row["O*NET-SOC Code"].strip()
            title = row["Title"].strip()
            desc = row["Description"].strip()
            if not is_valid_soc(code) or not title or not desc:
                rejected_occ += 1
                continue
            if code in occupations:
                duplicate_occ += 1
                continue
            occupations[code] = {"soc_code": code, "title": title, "description": desc}

    missing_target = [c for c in target_codes if c not in occupations]
    if missing_target:
        raise ValueError(f"Target O*NET-SOC codes missing from occupation_data.csv: {missing_target}")

    # 4. Extract Job Zones
    job_zones: dict[str, str] = {}
    with (raw_onet / "job_zones.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            code = row["O*NET-SOC Code"].strip()
            if code in target_set:
                job_zones[code] = row["Job Zone"].strip()

    # 5. Extract Alternate Titles (sorted deterministically)
    alt_titles: dict[str, list[str]] = {c: [] for c in target_codes}
    seen_alts: dict[str, set[str]] = {c: set() for c in target_codes}
    with (raw_onet / "job_titles.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            code = row["O*NET-SOC Code"].strip()
            if code in target_set:
                jt = row["Job Title"].strip()
                if jt and jt.lower() not in seen_alts[code]:
                    seen_alts[code].add(jt.lower())
                    alt_titles[code].append(jt)
    for c in target_codes:
        alt_titles[c].sort()

    # 6. Extract rated tables preserving IM vs LV scales and suppression flags
    def extract_rated(filename: str) -> tuple[list[dict[str, Any]], int]:
        items: list[dict[str, Any]] = []
        suppressed = 0
        with (raw_onet / filename).open(encoding="utf-8-sig", newline="") as f:
            for row in csv.DictReader(f):
                code = row["O*NET-SOC Code"].strip()
                if code not in target_set:
                    continue
                is_suppressed = row.get("Recommend Suppress", "").strip().upper() == "Y"
                is_not_relevant = row.get("Not Relevant", "").strip().upper() == "Y"
                if is_suppressed:
                    suppressed += 1
                items.append({
                    "soc_code": code,
                    "element_id": row["Element ID"].strip(),
                    "element_name": row["Element Name"].strip(),
                    "scale_id": row["Scale ID"].strip(),
                    "scale_name": row["Scale Name"].strip(),
                    "data_value": row["Data Value"].strip(),
                    "recommend_suppress": is_suppressed,
                    "not_relevant": is_not_relevant,
                })
        items.sort(key=lambda x: (x["soc_code"], x["element_id"], x["scale_id"]))
        return items, suppressed

    skills, skills_sup = extract_rated("essential_skills.csv")
    knowledge, know_sup = extract_rated("knowledge.csv")
    abilities, abil_sup = extract_rated("abilities.csv")
    activities, act_sup = extract_rated("work_activities.csv")

    # 7. Extract Software Skills
    software_skills: list[dict[str, Any]] = []
    with (raw_onet / "software_skills.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            code = row["O*NET-SOC Code"].strip()
            if code in target_set:
                software_skills.append({
                    "soc_code": code,
                    "workplace_example": row["Workplace Example"].strip(),
                    "element_id": row["Element ID"].strip(),
                    "element_name": row["Element Name"].strip(),
                    "hot_technology": row["Hot Technology"].strip().upper() == "Y",
                    "in_demand": row["In Demand"].strip().upper() == "Y",
                })
    software_skills.sort(key=lambda x: (x["soc_code"], x["element_id"], x["workplace_example"]))

    # 8. Extract Tasks
    tasks: list[dict[str, Any]] = []
    with (raw_onet / "task_statements.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            code = row["O*NET-SOC Code"].strip()
            if code in target_set:
                tasks.append({
                    "soc_code": code,
                    "task_id": row["Task ID"].strip(),
                    "task": row["Task"].strip(),
                    "task_type": row["Task Type"].strip(),
                })
    tasks.sort(key=lambda x: (x["soc_code"], x["task_id"]))

    # 9. Extract Related Occupations
    related: list[dict[str, Any]] = []
    with (raw_onet / "related_occupations.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            code = row["O*NET-SOC Code"].strip()
            if code in target_set:
                related.append({
                    "soc_code": code,
                    "related_soc_code": row["Related O*NET-SOC Code"].strip(),
                    "related_title": row["Related Title"].strip(),
                    "relatedness_tier": row["Relatedness Tier"].strip(),
                })
    related.sort(key=lambda x: (x["soc_code"], x["related_soc_code"], x["relatedness_tier"]))

    # Write deterministic working JSON files
    def write_json(path: Path, data: Any) -> None:
        path.write_text(json.dumps(data, indent=2, sort_keys=True) + "\n", encoding="utf-8")

    write_json(working_dir / "essential_skills.json", skills)
    write_json(working_dir / "knowledge.json", knowledge)
    write_json(working_dir / "abilities.json", abilities)
    write_json(working_dir / "work_activities.json", activities)
    write_json(working_dir / "software_skills.json", software_skills)
    write_json(working_dir / "task_statements.json", tasks)
    write_json(working_dir / "related_occupations.json", related)
    write_json(working_dir / "job_zones.json", job_zones)

    # 10. Career mapping report enriched with BLS crosswalk evidence
    mapping_report: list[dict[str, Any]] = []
    for m in CAREER_MAPPINGS:
        enriched_codes = []
        for c in m["onet_codes"]:
            enriched_codes.append({
                "onet_soc_code": c,
                "onet_title": occupations[c]["title"],
                "job_zone": job_zones.get(c, ""),
                "bls_crosswalk_matches": cw_map.get(c, []),
            })
        mapping_report.append({**m, "resolved_occupations": enriched_codes})

    write_json(validated_dir / "career_mapping_report.json", mapping_report)

    # 11. Build backend-compatible import-ready CSV for OnetIngestionAdapter
    import_csv = import_ready_dir / "onet_31_1_occupations.csv"
    with import_csv.open("w", encoding="utf-8", newline="") as f:
        writer = csv.writer(f, lineterminator="\n")
        writer.writerow([
            "O*NET-SOC Code", "Title", "Description", "Category",
            "Job Zone", "Alternate Titles", "Skills",
        ])
        for code in target_codes:
            occ = occupations[code]
            # Pick top IM (Importance) non-suppressed essential skills (never mixing LV!)
            im_skills = [
                s for s in skills
                if s["soc_code"] == code
                and s["scale_id"] == "IM"
                and not s["recommend_suppress"]
                and not s["not_relevant"]
            ]
            im_skills.sort(key=lambda s: (-float(s["data_value"]), s["element_name"]))
            skills_str = ";".join(
                f"{s['element_name']}:{min(5, max(1, round(float(s['data_value']))))}:true"
                for s in im_skills[:12]
            )
            alts_str = ";".join(alt_titles[code][:15])
            writer.writerow([
                occ["soc_code"],
                occ["title"],
                occ["description"],
                "Computer & Mathematical",
                job_zones.get(code, ""),
                alts_str,
                skills_str,
            ])

    # 12. Output SHA-256 manifest
    outputs = [
        working_dir / "essential_skills.json",
        working_dir / "knowledge.json",
        working_dir / "abilities.json",
        working_dir / "work_activities.json",
        working_dir / "software_skills.json",
        working_dir / "task_statements.json",
        working_dir / "related_occupations.json",
        working_dir / "job_zones.json",
        validated_dir / "career_mapping_report.json",
        import_csv,
    ]
    manifest = {
        "metadata": LICENSE_METADATA,
        "input_files": input_checksums,
        "counts": {
            "total_valid_occupations_in_release": len(occupations),
            "rejected_occupation_rows": rejected_occ,
            "duplicate_occupation_rows": duplicate_occ,
            "target_unique_onet_codes": len(target_codes),
            "essential_skill_rows": len(skills),
            "essential_skill_suppressed_rows": skills_sup,
            "knowledge_rows": len(knowledge),
            "knowledge_suppressed_rows": know_sup,
            "abilities_rows": len(abilities),
            "abilities_suppressed_rows": abil_sup,
            "work_activities_rows": len(activities),
            "work_activities_suppressed_rows": act_sup,
            "software_skill_rows": len(software_skills),
            "task_statement_rows": len(tasks),
            "related_occupation_rows": len(related),
            "job_zone_records": len(job_zones),
            "careers_mapped_report": len(mapping_report),
        },
        "target_codes": target_codes,
        "outputs": {
            str(p.relative_to(repo_root)).replace("\\", "/"): {
                "bytes": p.stat().st_size,
                "sha256": sha256_file(p),
            }
            for p in outputs
        },
    }
    write_json(manifests_dir / "onet_31_1_manifest.json", manifest)
    return manifest


if __name__ == "__main__":
    root = Path(__file__).resolve().parents[3]
    result = run_pipeline(root)
    print(json.dumps(result["counts"], indent=2))
