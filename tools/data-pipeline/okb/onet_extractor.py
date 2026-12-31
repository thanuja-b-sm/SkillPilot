"""Deterministic O*NET 31.1 extractor aligned with OKB V37–V39."""

from __future__ import annotations

import csv
import json
import re
from collections import Counter, defaultdict
from pathlib import Path
from typing import Any

from .config import (
    ONET_OUTPUT_DIR,
    ONET_RAW_DIR,
    ONET_REQUIRED_FILES,
    ONET_VERSION,
    RIASEC_ELEMENT_MAP,
)
from .manifest import build_manifest, write_manifest
from .models import parse_decimal_strict, write_jsonl
from .validation import ValidationReport

csv.field_size_limit(2**31 - 1)
SOC_REGEX = re.compile(r"^\d{2}-\d{4}\.\d{2}$")

CONCEPT_FILES = (
    ("essential_skills.csv", "SKILL", "ESSENTIAL_SKILL"),
    ("knowledge.csv", "KNOWLEDGE", "KNOWLEDGE"),
    ("abilities.csv", "UNSPECIFIED", "ABILITY"),
    ("work_activities.csv", "UNSPECIFIED", "WORK_ACTIVITY"),
)


def _require_files(source_dir: Path, required: tuple[str, ...]) -> list[Path]:
    missing = [name for name in required if not (source_dir / name).is_file()]
    if missing:
        raise FileNotFoundError(f"Missing required O*NET source files in {source_dir}: {missing}")
    return [source_dir / name for name in required]


def extract_onet(
    source_dir: Path = ONET_RAW_DIR,
    output_dir: Path = ONET_OUTPUT_DIR,
    release_version: str = ONET_VERSION,
) -> dict[str, Any]:
    source_files = _require_files(source_dir, ONET_REQUIRED_FILES)
    report = ValidationReport(provider="ONET", release_version=release_version)
    missing_counts: Counter[str] = Counter()

    # 1. Job titles / alternate labels
    alt_titles: dict[str, set[str]] = defaultdict(set)
    with (source_dir / "job_titles.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            code = (row.get("O*NET-SOC Code") or "").strip()
            title = (row.get("Job Title") or "").strip()
            if code and title:
                alt_titles[code].add(title)

    # 2. Job zones
    job_zones: dict[str, int | None] = {}
    with (source_dir / "job_zones.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            code = (row.get("O*NET-SOC Code") or "").strip()
            val, status = parse_decimal_strict(row.get("Job Zone"))
            if code and status in {"VALID", "ZERO"} and val is not None:
                job_zones[code] = int(float(val))

    # 3. Occupations
    occupations: dict[str, dict[str, Any]] = {}
    dup_occ_codes = 0
    invalid_soc_codes = 0
    with (source_dir / "occupation_data.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            code = (row.get("O*NET-SOC Code") or "").strip()
            if not SOC_REGEX.match(code):
                invalid_soc_codes += 1
                continue
            if code in occupations:
                dup_occ_codes += 1
                continue
            occupations[code] = {
                "provider": "ONET",
                "release_version": release_version,
                "external_id": code,
                "preferred_label": (row.get("Title") or "").strip(),
                "alt_labels": sorted(alt_titles.get(code, set())),
                "description": (row.get("Description") or "").strip() or None,
                "classification_code": code,
                "classification_scheme": "ONET-SOC",
                "source_status": "ACTIVE",
                "job_zone": job_zones.get(code),
                "missing_data_areas": [],
                "source_attributes": {"language": "en"},
            }

    # Track coverage per occupation for honest missing-data flags (no fabricated values)
    occ_area_coverage: dict[str, set[str]] = defaultdict(set)

    # 4. Canonical concepts + occ-concept relationships (preserving IM/LV verbatim!)
    concepts: dict[str, dict[str, Any]] = {}
    ocr_map: dict[tuple[str, str], dict[str, Any]] = {}
    invalid_ocr_endpoints = 0

    for filename, concept_kind, domain_tag in CONCEPT_FILES:
        with (source_dir / filename).open(encoding="utf-8-sig", newline="") as f:
            for row in csv.DictReader(f):
                occ_code = (row.get("O*NET-SOC Code") or "").strip()
                elem_id = (row.get("Element ID") or "").strip()
                elem_name = (row.get("Element Name") or "").strip()
                scale_id = (row.get("Scale ID") or "").strip()
                if occ_code not in occupations or not elem_id:
                    invalid_ocr_endpoints += 1
                    continue
                if elem_id not in concepts:
                    concepts[elem_id] = {
                        "provider": "ONET",
                        "release_version": release_version,
                        "external_id": elem_id,
                        "preferred_label": elem_name,
                        "alt_labels": [],
                        "description": None,
                        "concept_kind": concept_kind,
                        "source_concept_type": domain_tag,
                        "reuse_level": None,
                        "source_status": "ACTIVE",
                        "is_digital_skill": False,
                        "source_attributes": {"source_file": filename},
                    }
                val, val_status = parse_decimal_strict(row.get("Data Value"))
                if val_status == "MISSING":
                    missing_counts[f"{domain_tag.lower()}_missing_value"] += 1
                elif val_status == "INVALID":
                    missing_counts[f"{domain_tag.lower()}_invalid_value"] += 1

                occ_area_coverage[occ_code].add(domain_tag)
                key = (occ_code, elem_id)
                rel = ocr_map.get(key)
                if rel is None:
                    rel = {
                        "provider": "ONET",
                        "release_version": release_version,
                        "source_occ_external_id": occ_code,
                        "source_concept_external_id": elem_id,
                        "relation_type": "UNSPECIFIED",
                        "onet_importance": None,
                        "onet_level": None,
                        "source_attributes": {
                            "domain": domain_tag,
                            "source_file": filename,
                            "scales": {},
                        },
                    }
                    ocr_map[key] = rel

                if scale_id == "IM" and val_status in {"VALID", "ZERO"}:
                    rel["onet_importance"] = val
                elif scale_id == "LV" and val_status in {"VALID", "ZERO"}:
                    rel["onet_level"] = val

                rel["source_attributes"]["scales"][scale_id] = {
                    "scale_name": (row.get("Scale Name") or "").strip() or None,
                    "data_value": val,
                    "value_status": val_status,
                    "n": (row.get("N") or "").strip() or None,
                    "standard_error": (row.get("Standard Error") or "").strip() or None,
                    "recommend_suppress": (row.get("Recommend Suppress") or "").strip() or None,
                    "not_relevant": (row.get("Not Relevant") or "").strip() or None,
                    "date": (row.get("Date") or "").strip() or None,
                    "domain_source": (row.get("Domain Source") or "").strip() or None,
                }

    # 5. Software skills (technology examples)
    software_rows = 0
    with (source_dir / "software_skills.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            software_rows += 1
            occ_code = (row.get("O*NET-SOC Code") or "").strip()
            elem_id = (row.get("Element ID") or "").strip()
            elem_name = (row.get("Element Name") or "").strip()
            if occ_code not in occupations or not elem_id:
                invalid_ocr_endpoints += 1
                continue
            occ_area_coverage[occ_code].add("SOFTWARE_SKILL")
            if elem_id not in concepts:
                concepts[elem_id] = {
                    "provider": "ONET",
                    "release_version": release_version,
                    "external_id": elem_id,
                    "preferred_label": elem_name,
                    "alt_labels": [],
                    "description": None,
                    "concept_kind": "SKILL",
                    "source_concept_type": "SOFTWARE_SKILL",
                    "reuse_level": None,
                    "source_status": "ACTIVE",
                    "is_digital_skill": True,
                    "source_attributes": {"source_file": "software_skills.csv"},
                }
            key = (occ_code, elem_id)
            if key not in ocr_map:
                ocr_map[key] = {
                    "provider": "ONET",
                    "release_version": release_version,
                    "source_occ_external_id": occ_code,
                    "source_concept_external_id": elem_id,
                    "relation_type": "UNSPECIFIED",
                    "onet_importance": None,
                    "onet_level": None,
                    "source_attributes": {
                        "domain": "SOFTWARE_SKILL",
                        "source_file": "software_skills.csv",
                        "examples": [],
                    },
                }
            ex = (row.get("Workplace Example") or "").strip()
            if ex:
                examples = ocr_map[key]["source_attributes"].setdefault("examples", [])
                if ex not in examples:
                    examples.append(ex)
                    examples.sort()

    # 6. Verbatim source RIASEC profiles (career_interest_types.csv)
    riasec_map: dict[str, dict[str, Any]] = {}
    with (source_dir / "career_interest_types.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            occ_code = (row.get("O*NET-SOC Code") or "").strip()
            elem_id = (row.get("Element ID") or "").strip()
            field_name = RIASEC_ELEMENT_MAP.get(elem_id)
            if not field_name or occ_code not in occupations:
                continue
            occ_area_coverage[occ_code].add("INTERESTS")
            profile = riasec_map.setdefault(occ_code, {
                "provider": "ONET",
                "release_version": release_version,
                "source_occ_external_id": occ_code,
                "r_score": None,
                "i_score": None,
                "a_score": None,
                "s_score": None,
                "e_score": None,
                "c_score": None,
                "scale_name": (row.get("Scale Name") or "").strip() or None,
                "date_updated": (row.get("Date") or "").strip() or None,
                "domain_source": (row.get("Domain Source") or "").strip() or None,
            })
            val, val_status = parse_decimal_strict(row.get("Data Value"))
            if val_status in {"VALID", "ZERO"}:
                profile[field_name] = val
            else:
                missing_counts["riasec_missing_or_invalid_dim"] += 1

    # Flag missing major data areas honestly on every occupation
    expected_areas = ("INTERESTS", "ESSENTIAL_SKILL", "KNOWLEDGE", "SOFTWARE_SKILL")
    incomplete_core_ict: list[str] = []
    for code, occ in occupations.items():
        present = occ_area_coverage.get(code, set())
        missing = [a for a in expected_areas if a not in present]
        occ["missing_data_areas"] = missing
        if code.startswith("15-") and missing:
            incomplete_core_ict.append(code)

    # Sort deterministically before writing
    occupations_sorted = [occupations[k] for k in sorted(occupations)]
    concepts_sorted = [concepts[k] for k in sorted(concepts)]
    ocr_sorted = [ocr_map[k] for k in sorted(ocr_map)]
    riasec_sorted = [riasec_map[k] for k in sorted(riasec_map)]

    output_dir.mkdir(parents=True, exist_ok=True)
    p_occ = output_dir / "occupations.jsonl"
    p_con = output_dir / "concepts.jsonl"
    p_ocr = output_dir / "occupation_concept_relationships.jsonl"
    p_riasec = output_dir / "source_riasec_profiles.jsonl"
    p_val = output_dir / "validation_report.json"
    p_manifest = output_dir / "manifest.json"

    core_ict = [c for c in occupations if c.startswith("15-")]
    core_ict_complete = sum(1 for c in core_ict if not occupations[c]["missing_data_areas"])

    counts = {
        "occupations": write_jsonl(p_occ, occupations_sorted),
        "concepts": write_jsonl(p_con, concepts_sorted),
        "occupation_concept_relationships": write_jsonl(p_ocr, ocr_sorted),
        "source_riasec_profiles": write_jsonl(p_riasec, riasec_sorted),
        "source_software_skill_rows": software_rows,
        "core_ict_occupations": len(core_ict),
        "core_ict_complete_four_areas": core_ict_complete,
    }

    # Validation checks
    if invalid_soc_codes == 0 and dup_occ_codes == 0:
        report.pass_check("onet_occupation_ids", f"All {counts['occupations']} O*NET-SOC codes are valid and unique.")
    else:
        report.fail("onet_occupation_ids", "Invalid or duplicate O*NET-SOC codes found.", invalid=invalid_soc_codes, duplicates=dup_occ_codes)

    incomplete_riasec = sum(
        1 for p in riasec_sorted
        if any(p[k] is None for k in ("r_score", "i_score", "a_score", "s_score", "e_score", "c_score"))
    )
    if incomplete_riasec > 0:
        report.warn("onet_riasec_completeness", f"{incomplete_riasec} RIASEC profile(s) have missing dimensions.", count=incomplete_riasec)
    else:
        report.pass_check("onet_riasec_completeness", f"All {counts['source_riasec_profiles']} RIASEC profiles have all 6 dimensions.")

    if incomplete_core_ict:
        report.warn(
            "onet_core_ict_missing_areas",
            f"{len(incomplete_core_ict)} core ICT (15-xxxx) occupation(s) lack one or more major data areas; preserved truthfully without fabrication.",
            codes=sorted(incomplete_core_ict),
        )
    else:
        report.pass_check("onet_core_ict_missing_areas", "All core ICT occupations have complete data areas.")

    if invalid_ocr_endpoints > 0:
        report.warn(
            "onet_skipped_unmatched_endpoints",
            f"Skipped {invalid_ocr_endpoints} row(s) referencing non-catalog occupation codes or blank element IDs.",
            count=invalid_ocr_endpoints,
        )
    else:
        report.pass_check("onet_skipped_unmatched_endpoints", "All O*NET concept rows matched catalog occupations.")

    val_dict = report.to_dict()
    p_val.write_text(json.dumps(val_dict, ensure_ascii=False, indent=2, sort_keys=True) + "\n", encoding="utf-8", newline="\n")

    manifest = build_manifest(
        provider="ONET",
        release_version=release_version,
        source_files=source_files,
        output_files=[p_occ, p_con, p_ocr, p_riasec, p_val],
        record_counts=counts,
        duplicate_counts={"duplicate_occupation_codes": dup_occ_codes},
        quarantine_counts={"invalid_soc_codes": invalid_soc_codes},
        missing_field_counts=dict(missing_counts),
        validation_summary=val_dict,
        extraction_config={
            "preserve_original_scales": True,
            "convert_to_0_5_rubric": False,
            "fabricate_missing_data": False,
        },
    )
    write_manifest(p_manifest, manifest)
    return manifest
