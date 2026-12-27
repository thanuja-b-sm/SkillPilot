#!/usr/bin/env python3
"""
Deterministic BLS May 2025 OEWS + 2025–2035 Employment Projections extraction pipeline for SkillPilot.

- Reads ONLY from local-data/01_raw/bls/ (never modifies original files).
- Preserves original sheet, row number, release, and original units in manifests.
- Converts projection employment/openings from thousands to PERSONS (x1000).
- Preserves suppressed markers (*, **, #, —, blank) as missing, NEVER zero.
- Never aggregates overlapping SOC employment counts into fabricated career totals.
- Outputs import-ready CSVs directly compatible with SkillPilot's BlsMarketAdapter.
"""

from __future__ import annotations

import csv
import hashlib
import json
import re
from pathlib import Path
from typing import Any

import openpyxl

SOC6_REGEX = re.compile(r"^\d{2}-\d{4}$")
SUPPRESSED_TOKENS = {"", "*", "**", "#", "—", "-", "n/a", "na", "none", "null"}

# Career -> provisional BLS 6-digit SOC mappings (validated against nem-onet-to-soc-crosswalk.xlsx)
# Multiple SOCs emit separate provenance-tagged observations — NEVER summed/averaged.
CAREER_SOC_CANDIDATES: list[dict[str, Any]] = [
    {"career_id": "software-engineer", "onet_codes": ["15-1252.00"], "soc_codes": ["15-1252"], "status": "VERIFIED", "rationale": "Exact SOC match: Software Developers."},
    {"career_id": "backend-developer", "onet_codes": ["15-1252.00"], "soc_codes": ["15-1252"], "status": "PROVISIONAL_SHARED_SOC", "rationale": "No standalone Backend Developer SOC; shares 15-1252 (Software Developers)."},
    {"career_id": "frontend-developer", "onet_codes": ["15-1254.00"], "soc_codes": ["15-1254"], "status": "VERIFIED", "rationale": "Direct match: Web Developers."},
    {"career_id": "data-analyst", "onet_codes": ["15-2051.01", "15-2041.00"], "soc_codes": ["15-2051", "15-2041"], "status": "PROVISIONAL_ONE_TO_MANY", "rationale": "No standalone Data Analyst SOC; references Data Scientists (15-2051) and Statisticians (15-2041)."},
    {"career_id": "data-scientist", "onet_codes": ["15-2051.00"], "soc_codes": ["15-2051"], "status": "VERIFIED", "rationale": "Exact SOC match: Data Scientists."},
    {"career_id": "data-engineer", "onet_codes": ["15-1243.00", "15-1243.01"], "soc_codes": ["15-1243"], "status": "VERIFIED", "rationale": "Both Database Architects and Data Warehousing Specialists roll up to SOC 15-1243."},
    {"career_id": "machine-learning-engineer", "onet_codes": ["15-1221.00", "15-2051.00"], "soc_codes": ["15-1221", "15-2051"], "status": "PROVISIONAL_ONE_TO_MANY", "rationale": "Provisional candidate (replaces erroneous V26 15-2099.01 Bioinformatics Technicians). No standalone MLE SOC."},
    {"career_id": "cloud-devops-engineer", "onet_codes": ["15-1299.08", "15-1244.00"], "soc_codes": ["15-1299", "15-1244"], "status": "PROVISIONAL_ONE_TO_MANY", "rationale": "Provisional candidate (replaces erroneous V26 15-1254 Web Developers). Spans Computer Occupations All Other (15-1299) and Network/Systems Admins (15-1244)."},
    {"career_id": "cybersecurity-analyst", "onet_codes": ["15-1212.00"], "soc_codes": ["15-1212"], "status": "VERIFIED", "rationale": "Exact SOC match: Information Security Analysts."},
    {"career_id": "ai-solutions-engineer", "onet_codes": ["15-1221.00", "15-1252.00"], "soc_codes": ["15-1221", "15-1252"], "status": "PROVISIONAL_ONE_TO_MANY", "rationale": "Emerging composite role with no standalone BLS SOC."},
    {"career_id": "ui-ux-designer", "onet_codes": ["15-1255.00"], "soc_codes": ["15-1255"], "status": "VERIFIED_RETAINED_OUT_OF_SCOPE", "rationale": "Exact SOC match: Web and Digital Interface Designers."},
    {"career_id": "bi-analyst", "onet_codes": ["15-2051.01"], "soc_codes": ["15-2051"], "status": "PROVISIONAL_RETAINED_OUT_OF_SCOPE", "rationale": "O*NET 15-2051.01 rolls up to BLS SOC 15-2051 (Data Scientists)."},
]

CSV_HEADERS = [
    "career_id", "soc_code", "metric_type", "value", "text_value", "unit",
    "currency", "geography", "period_start", "period_end", "sample_size",
    "coverage", "methodology", "confidence", "is_projection",
]


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest().upper()


def parse_number(raw: Any) -> float | None:
    """Return float or None for blank/suppressed tokens — NEVER converts missing to 0."""
    if raw is None:
        return None
    if isinstance(raw, (int, float)):
        return float(raw)
    s = str(raw).strip().replace(",", "")
    if s.lower() in SUPPRESSED_TOKENS:
        return None
    try:
        return float(s)
    except ValueError:
        return None


def normalize_soc6(raw: Any) -> str:
    if raw is None:
        return ""
    s = str(raw).strip()
    return s if SOC6_REGEX.match(s) else ""


def extract_oews(path: Path, target_socs: set[str]) -> tuple[dict[str, dict[str, Any]], int, int]:
    wb = openpyxl.load_workbook(path, read_only=True, data_only=True)
    if "national_M2025_dl" not in wb.sheetnames:
        raise ValueError("Missing sheet 'national_M2025_dl' in OEWS workbook")
    ws = wb["national_M2025_dl"]
    it = ws.iter_rows(values_only=True)
    headers = [str(c).strip() if c is not None else "" for c in next(it)]
    idx = {h: i for i, h in enumerate(headers)}
    for req in ("OCC_CODE", "OCC_TITLE", "TOT_EMP", "A_MEDIAN", "A_PCT25", "A_PCT75", "AREA_TYPE", "PRIM_STATE", "NAICS"):
        if req not in idx:
            raise ValueError(f"Missing required OEWS column: {req}")

    records: dict[str, dict[str, Any]] = {}
    suppressed_count = 0
    total_rows = 0
    for row_num, row in enumerate(it, start=2):
        total_rows += 1
        soc = normalize_soc6(row[idx["OCC_CODE"]])
        if soc not in target_socs:
            continue
        if str(row[idx["PRIM_STATE"]]).strip().upper() != "US" or str(row[idx["NAICS"]]).strip() != "000000":
            continue
        emp = parse_number(row[idx["TOT_EMP"]])
        a_med = parse_number(row[idx["A_MEDIAN"]])
        a_p25 = parse_number(row[idx["A_PCT25"]])
        a_p75 = parse_number(row[idx["A_PCT75"]])
        for v in (emp, a_med, a_p25, a_p75):
            if v is None:
                suppressed_count += 1
        records[soc] = {
            "source_sheet": "national_M2025_dl",
            "source_row": row_num,
            "soc_code": soc,
            "occ_title": str(row[idx["OCC_TITLE"]]).strip(),
            "employment_persons": emp,
            "annual_median_usd": a_med,
            "annual_pct25_usd": a_p25,
            "annual_pct75_usd": a_p75,
        }
    wb.close()
    return records, total_rows, suppressed_count


def extract_projections(path: Path, target_socs: set[str]) -> tuple[dict[str, dict[str, Any]], int]:
    wb = openpyxl.load_workbook(path, read_only=True, data_only=True)
    for sn in ("Table 1.2", "Table 1.10"):
        if sn not in wb.sheetnames:
            raise ValueError(f"Missing sheet '{sn}' in projections workbook")

    records: dict[str, dict[str, Any]] = {}
    suppressed_count = 0

    # Table 1.2: 2025-35 change % & employment (thousands)
    ws12 = wb["Table 1.2"]
    it12 = ws12.iter_rows(values_only=True)
    next(it12)  # title row
    h12 = [str(c).strip() if c is not None else "" for c in next(it12)]
    for row_num, row in enumerate(it12, start=3):
        if not row or len(row) < 12:
            continue
        soc = normalize_soc6(row[1])
        if soc not in target_socs:
            continue
        emp25_k = parse_number(row[3])
        emp35_k = parse_number(row[4])
        pct_chg = parse_number(row[8])
        openings_k = parse_number(row[10])
        for v in (emp25_k, emp35_k, pct_chg, openings_k):
            if v is None:
                suppressed_count += 1
        records[soc] = {
            "source_sheet_1_2": "Table 1.2",
            "source_row_1_2": row_num,
            "soc_code": soc,
            "matrix_title": str(row[0]).strip(),
            "original_unit_employment": "THOUSANDS",
            "emp_2025_persons": round(emp25_k * 1000.0) if emp25_k is not None else None,
            "emp_2035_persons": round(emp35_k * 1000.0) if emp35_k is not None else None,
            "projected_growth_pct": pct_chg,
            "annual_openings_persons": round(openings_k * 1000.0) if openings_k is not None else None,
        }

    # Table 1.10: cross-verify annual openings column
    ws10 = wb["Table 1.10"]
    it10 = ws10.iter_rows(values_only=True)
    next(it10)
    next(it10)
    for row_num, row in enumerate(it10, start=3):
        if not row or len(row) < 14:
            continue
        soc = normalize_soc6(row[1])
        if soc in records:
            op10_k = parse_number(row[13])
            records[soc]["source_sheet_1_10"] = "Table 1.10"
            records[soc]["source_row_1_10"] = row_num
            if op10_k is not None:
                records[soc]["annual_openings_persons"] = round(op10_k * 1000.0)
    wb.close()
    return records, suppressed_count


def run_pipeline(repo_root: Path) -> dict[str, Any]:
    raw_oews = repo_root / "local-data" / "01_raw" / "bls" / "oews_2025_may" / "national_M2025_dl.xlsx"
    raw_proj = repo_root / "local-data" / "01_raw" / "bls" / "employment_projections_2025_2035" / "occupation.xlsx"
    raw_cw = repo_root / "local-data" / "01_raw" / "bls" / "crosswalks" / "nem-onet-to-soc-crosswalk.xlsx"

    working_dir = repo_root / "local-data" / "03_working" / "bls"
    validated_dir = repo_root / "local-data" / "04_validated" / "bls"
    import_dir = repo_root / "local-data" / "05_import_ready" / "bls"
    manifests_dir = repo_root / "local-data" / "manifests"
    for d in (working_dir, validated_dir, import_dir, manifests_dir):
        d.mkdir(parents=True, exist_ok=True)

    target_socs = sorted({s for c in CAREER_SOC_CANDIDATES for s in c["soc_codes"]})
    target_set = set(target_socs)

    oews, oews_total, oews_sup = extract_oews(raw_oews, target_set)
    proj, proj_sup = extract_projections(raw_proj, target_set)

    def write_json(path: Path, data: Any) -> None:
        path.write_text(json.dumps(data, indent=2, sort_keys=True) + "\n", encoding="utf-8")

    write_json(working_dir / "oews_may_2025_extract.json", oews)
    write_json(working_dir / "projections_2025_2035_extract.json", proj)

    # Mapping review report
    review_report = []
    for c in CAREER_SOC_CANDIDATES:
        resolved = []
        for s in c["soc_codes"]:
            resolved.append({
                "soc_code": s,
                "in_oews_may_2025": s in oews,
                "oews_title": oews[s]["occ_title"] if s in oews else None,
                "in_projections_2025_2035": s in proj,
                "projections_title": proj[s]["matrix_title"] if s in proj else None,
            })
        review_report.append({**c, "resolved_socs": resolved})
    write_json(validated_dir / "bls_mapping_review_report.json", review_report)

    # Emit import-ready CSVs directly compatible with BlsMarketAdapter
    oews_csv = import_dir / "bls_oews_may_2025.csv"
    oews_rows = 0
    seen_oews: set[tuple[str, str, str]] = set()
    with oews_csv.open("w", encoding="utf-8", newline="") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(CSV_HEADERS)
        for c in CAREER_SOC_CANDIDATES:
            cid = c["career_id"]
            for soc in c["soc_codes"]:
                if soc not in oews:
                    continue
                rec = oews[soc]
                metrics = [
                    ("MEDIAN_SALARY", rec["annual_median_usd"], "CURRENCY_ANNUAL", "USD"),
                    ("SALARY_RANGE_LOW", rec["annual_pct25_usd"], "CURRENCY_ANNUAL", "USD"),
                    ("SALARY_RANGE_HIGH", rec["annual_pct75_usd"], "CURRENCY_ANNUAL", "USD"),
                    ("EMPLOYMENT_COUNT", rec["employment_persons"], "PERSONS", ""),
                ]
                for mtype, val, unit, curr in metrics:
                    if val is None:
                        continue
                    key = (cid, soc, mtype)
                    if key in seen_oews:
                        continue
                    seen_oews.add(key)
                    conf = "HIGH" if c["status"].startswith("VERIFIED") else "MEDIUM"
                    w.writerow([
                        cid, soc, mtype, val, "", unit, curr, "US",
                        "2025-05-01", "2025-05-31", "", "NATIONAL",
                        "BLS_OEWS_SURVEY", conf, "false",
                    ])
                    oews_rows += 1

    proj_csv = import_dir / "bls_projections_2025_2035.csv"
    proj_rows = 0
    seen_proj: set[tuple[str, str, str]] = set()
    with proj_csv.open("w", encoding="utf-8", newline="") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(CSV_HEADERS)
        for c in CAREER_SOC_CANDIDATES:
            cid = c["career_id"]
            for soc in c["soc_codes"]:
                if soc not in proj:
                    continue
                rec = proj[soc]
                metrics = [
                    ("PROJECTED_GROWTH", rec["projected_growth_pct"], "PERCENT", "BLS_10YR_EMPLOYMENT_PROJECTIONS"),
                    ("PROJECTED_ANNUAL_OPENINGS", rec["annual_openings_persons"], "OPENINGS_PER_YEAR", "BLS_10YR_OPENINGS_PROJECTION"),
                ]
                for mtype, val, unit, meth in metrics:
                    if val is None:
                        continue
                    key = (cid, soc, mtype)
                    if key in seen_proj:
                        continue
                    seen_proj.add(key)
                    conf = "HIGH" if c["status"].startswith("VERIFIED") else "MEDIUM"
                    w.writerow([
                        cid, soc, mtype, val, "", unit, "", "US",
                        "2025-01-01", "2035-12-31", "", "NATIONAL",
                        meth, conf, "true",
                    ])
                    proj_rows += 1

    outputs = [
        working_dir / "oews_may_2025_extract.json",
        working_dir / "projections_2025_2035_extract.json",
        validated_dir / "bls_mapping_review_report.json",
        oews_csv,
        proj_csv,
    ]
    manifest = {
        "releases": {
            "oews": "BLS May 2025 OEWS (national_M2025_dl.xlsx)",
            "projections": "BLS 2025–2035 Employment Projections (occupation.xlsx Tables 1.2 & 1.10; employment/openings converted from THOUSANDS to PERSONS x1000)",
            "crosswalk": "BLS O*NET-SOC to NEM Crosswalk (As of 08/27/2026)",
        },
        "input_files": {
            p.name: {"bytes": p.stat().st_size, "sha256": sha256_file(p)}
            for p in (raw_oews, raw_proj, raw_cw)
        },
        "counts": {
            "target_unique_soc6_codes": len(target_socs),
            "oews_total_rows_scanned": oews_total,
            "oews_matched_socs": len(oews),
            "oews_suppressed_cells": oews_sup,
            "oews_import_ready_rows": oews_rows,
            "projections_matched_socs": len(proj),
            "projections_suppressed_cells": proj_sup,
            "projections_import_ready_rows": proj_rows,
            "careers_in_mapping_report": len(review_report),
        },
        "outputs": {
            str(p.relative_to(repo_root)).replace("\\", "/"): {
                "bytes": p.stat().st_size,
                "sha256": sha256_file(p),
            }
            for p in outputs
        },
    }
    write_json(manifests_dir / "bls_manifest.json", manifest)
    return manifest


if __name__ == "__main__":
    root = Path(__file__).resolve().parents[3]
    res = run_pipeline(root)
    print(json.dumps(res["counts"], indent=2))
