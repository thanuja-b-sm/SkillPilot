"""Deterministic ESCO v1.2.1 full-corpus extractor aligned with OKB V37–V39."""

from __future__ import annotations

import csv
import json
from collections import Counter, defaultdict
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from .config import (
    ESCO_EXTRACTED_DIR,
    ESCO_OUTPUT_DIR,
    ESCO_REQUIRED_FILES,
    ESCO_VERSION,
)
from .manifest import build_manifest, write_manifest
from .models import payload_sha256, split_multiline_labels, write_jsonl
from .validation import ValidationReport

csv.field_size_limit(2**31 - 1)


def _map_concept_kind(raw_skill_type: str | None) -> str:
    val = (raw_skill_type or "").strip().lower()
    if val == "skill/competence":
        return "SKILL"
    if val == "knowledge":
        return "KNOWLEDGE"
    return "UNSPECIFIED"


def _map_occ_skill_rel_type(raw_rel: str | None) -> str:
    val = (raw_rel or "").strip().lower()
    if val == "essential":
        return "ESSENTIAL"
    if val == "optional":
        return "OPTIONAL"
    return "UNSPECIFIED"


def _require_files(source_dir: Path, required: tuple[str, ...]) -> list[Path]:
    missing = [name for name in required if not (source_dir / name).is_file()]
    if missing:
        raise FileNotFoundError(f"Missing required ESCO source files in {source_dir}: {missing}")
    return [source_dir / name for name in required]


def _parse_utc_timestamp(raw: str | None) -> tuple[datetime | None, str]:
    """Parse an ISO-8601 timestamp as UTC. Returns (dt_or_None, status)."""
    if raw is None or raw.strip() == "":
        return None, "MISSING"
    text = raw.strip()
    if text.endswith("Z"):
        text = text[:-1] + "+00:00"
    try:
        dt = datetime.fromisoformat(text)
    except ValueError:
        return None, "INVALID"
    if dt.tzinfo is None:
        dt = dt.replace(tzinfo=timezone.utc)
    else:
        dt = dt.astimezone(timezone.utc)
    return dt, "VALID"


def _substantive_payload(record: dict[str, Any]) -> dict[str, Any]:
    """Return a shallow copy excluding only modifiedDate (source_modified_at)."""
    return {k: v for k, v in record.items() if k != "source_modified_at"}


def _resolve_entities(
    *,
    source_file: str,
    entity_kind: str,
    rows: list[tuple[int, str, dict[str, Any]]],
    audit_out: list[dict[str, Any]],
) -> tuple[dict[str, dict[str, Any]], dict[str, int]]:
    """
    Deterministic, input-order-independent duplicate resolution using separate
    full-row and substantive (excluding modifiedDate) SHA-256 hashes.

    Emitted resolution_status values strictly match OkbEnums.RawResolutionStatus:
    - CANONICALIZED
    - IDENTICAL_DUPLICATE (exact duplicates and modifiedDate-only updates)
    - CONFLICT_QUARANTINED (genuine substantive conflict: ENTIRE UUID group excluded from canonical output)
    """
    grouped: dict[str, list[tuple[int, str, str, dict[str, Any]]]] = defaultdict(list)
    for row_num, ext_id, record in rows:
        full_sha = payload_sha256(record)
        sub_sha = payload_sha256(_substantive_payload(record))
        grouped[ext_id].append((row_num, full_sha, sub_sha, record))

    canonical: dict[str, dict[str, Any]] = {}
    stats = {
        "exact_duplicate_groups": 0,
        "exact_duplicate_rows": 0,
        "metadata_only_duplicate_groups": 0,
        "metadata_only_duplicate_rows": 0,
        "conflict_groups": 0,
        "conflict_rows": 0,
        "invalid_or_missing_timestamps": 0,
    }

    for ext_id in sorted(grouped):
        items = grouped[ext_id]
        if len(items) == 1:
            row_num, full_sha, sub_sha, record = items[0]
            out = dict(record)
            out["payload_sha256"] = full_sha
            out["substantive_sha256"] = sub_sha
            out["source_file"] = source_file
            out["source_row_number"] = row_num
            out["resolution_status"] = "CANONICALIZED"
            canonical[ext_id] = out
            continue

        unique_sub = {item[2] for item in items}
        unique_full = {item[1] for item in items}

        # Case C: Genuine substantive conflict -> quarantine ENTIRE UUID group!
        if len(unique_sub) > 1:
            stats["conflict_groups"] += 1
            stats["conflict_rows"] += len(items)
            for row_num, full_sha, sub_sha, record in sorted(items, key=lambda x: (x[0], x[1])):
                audit_out.append({
                    "entity_kind": entity_kind,
                    "external_id": ext_id,
                    "source_file": source_file,
                    "source_row_number": row_num,
                    "payload_sha256": full_sha,
                    "substantive_sha256": sub_sha,
                    "selected_canonical_source_row": None,
                    "selected_canonical_payload_sha256": None,
                    "resolution_status": "CONFLICT_QUARANTINED",
                    "resolution_rationale": f"Genuine substantive payload conflict for {entity_kind} external_id={ext_id}; entire UUID group quarantined.",
                    "quarantine_reason": f"Substantive hash mismatch across {len(items)} rows ({len(unique_sub)} distinct substantive payloads).",
                    "raw_payload": record,
                })
            continue

        # Case A: Exact duplicate (all fields identical)
        if len(unique_full) == 1:
            stats["exact_duplicate_groups"] += 1
            stats["exact_duplicate_rows"] += len(items) - 1
            # Deterministic order-independent tie-break (same payload; pick smallest full_sha then row_num)
            winner_row, winner_full, winner_sub, winner_rec = min(items, key=lambda x: (x[1], x[0]))
            out = dict(winner_rec)
            out["payload_sha256"] = winner_full
            out["substantive_sha256"] = winner_sub
            out["source_file"] = source_file
            out["source_row_number"] = winner_row
            out["resolution_status"] = "CANONICALIZED"
            canonical[ext_id] = out
            for row_num, full_sha, sub_sha, record in sorted(items, key=lambda x: (x[0], x[1])):
                if row_num == winner_row and full_sha == winner_full:
                    continue
                audit_out.append({
                    "entity_kind": entity_kind,
                    "external_id": ext_id,
                    "source_file": source_file,
                    "source_row_number": row_num,
                    "payload_sha256": full_sha,
                    "substantive_sha256": sub_sha,
                    "selected_canonical_source_row": winner_row,
                    "selected_canonical_payload_sha256": winner_full,
                    "resolution_status": "IDENTICAL_DUPLICATE",
                    "resolution_rationale": "Exact duplicate; all fields identical.",
                    "quarantine_reason": None,
                    "raw_payload": record,
                })
            continue

        # Case B: Only modifiedDate differs -> pick latest valid UTC timestamp; deterministic tie-break
        stats["metadata_only_duplicate_groups"] += 1
        stats["metadata_only_duplicate_rows"] += len(items) - 1
        scored: list[tuple[tuple[int, float, str], int, str, str, dict[str, Any], str]] = []
        for row_num, full_sha, sub_sha, record in items:
            dt, ts_status = _parse_utc_timestamp(record.get("source_modified_at"))
            if ts_status != "VALID":
                stats["invalid_or_missing_timestamps"] += 1
            rank = (1 if dt is not None else 0, dt.timestamp() if dt is not None else float("-inf"), full_sha)
            scored.append((rank, row_num, full_sha, sub_sha, record, ts_status))

        scored.sort(key=lambda x: x[0], reverse=True)
        _, winner_row, winner_full, winner_sub, winner_rec, winner_ts_status = scored[0]

        out = dict(winner_rec)
        out["payload_sha256"] = winner_full
        out["substantive_sha256"] = winner_sub
        out["source_file"] = source_file
        out["source_row_number"] = winner_row
        out["resolution_status"] = "CANONICALIZED"
        canonical[ext_id] = out

        for _, row_num, full_sha, sub_sha, record, ts_status in scored[1:]:
            if ts_status != "VALID" and winner_ts_status == "VALID":
                rationale = f"modifiedDate-only difference; superseded row had {ts_status} timestamp ({record.get('source_modified_at')!r}); valid newer timestamp retained ({winner_rec.get('source_modified_at')!r})."
            elif ts_status != "VALID" and winner_ts_status != "VALID":
                rationale = f"modifiedDate-only difference; both rows lacked valid timestamps ({ts_status}/{winner_ts_status}); deterministic hash tie-break retained."
            elif record.get("source_modified_at") == winner_rec.get("source_modified_at"):
                rationale = "modifiedDate-only difference; equal timestamps resolved via deterministic hash tie-break."
            else:
                rationale = f"modifiedDate-only difference; newer timestamp retained ({winner_rec.get('source_modified_at')!r} over {record.get('source_modified_at')!r})."
            audit_out.append({
                "entity_kind": entity_kind,
                "external_id": ext_id,
                "source_file": source_file,
                "source_row_number": row_num,
                "payload_sha256": full_sha,
                "substantive_sha256": sub_sha,
                "selected_canonical_source_row": winner_row,
                "selected_canonical_payload_sha256": winner_full,
                "resolution_status": "IDENTICAL_DUPLICATE",
                "resolution_rationale": rationale,
                "quarantine_reason": None,
                "raw_payload": record,
            })

    return canonical, stats


def extract_esco(
    source_dir: Path = ESCO_EXTRACTED_DIR,
    output_dir: Path = ESCO_OUTPUT_DIR,
    release_version: str = ESCO_VERSION,
) -> dict[str, Any]:
    source_files = _require_files(source_dir, ESCO_REQUIRED_FILES)
    report = ValidationReport(provider="ESCO", release_version=release_version)
    audit_records: list[dict[str, Any]] = []
    missing_counts: Counter[str] = Counter()

    # 1. Digital skills collection lookup
    digital_uris: set[str] = set()
    with (source_dir / "digitalSkillsCollection_en.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            uri = (row.get("conceptUri") or "").strip()
            if uri:
                digital_uris.add(uri)

    # 2. Occupations (streaming read)
    raw_occ_rows: list[tuple[int, str, dict[str, Any]]] = []
    with (source_dir / "occupations_en.csv").open(encoding="utf-8-sig", newline="") as f:
        for idx, row in enumerate(csv.DictReader(f), start=2):
            ext_id = (row.get("conceptUri") or "").strip()
            if not ext_id:
                missing_counts["occupation_blank_uri"] += 1
                continue
            label = (row.get("preferredLabel") or "").strip()
            if not label:
                missing_counts["occupation_blank_preferred_label"] += 1
            raw_occ_rows.append((idx, ext_id, {
                "provider": "ESCO",
                "release_version": release_version,
                "external_id": ext_id,
                "preferred_label": label,
                "alt_labels": split_multiline_labels(row.get("altLabels")),
                "description": (row.get("description") or "").strip() or None,
                "classification_code": (row.get("iscoGroup") or "").strip() or None,
                "classification_scheme": "ISCO-08",
                "source_status": (row.get("status") or "").strip() or None,
                "source_modified_at": (row.get("modifiedDate") or "").strip() or None,
                "source_attributes": {
                    "conceptType": (row.get("conceptType") or "").strip() or None,
                    "code": (row.get("code") or "").strip() or None,
                    "naceCode": (row.get("naceCode") or "").strip() or None,
                    "inScheme": (row.get("inScheme") or "").strip() or None,
                    "definition": (row.get("definition") or "").strip() or None,
                    "scopeNote": (row.get("scopeNote") or "").strip() or None,
                    "language": "en",
                },
            }))

    occ_map, occ_stats = _resolve_entities(
        source_file="occupations_en.csv",
        entity_kind="OCCUPATION",
        rows=raw_occ_rows,
        audit_out=audit_records,
    )

    # 3. Skills / knowledge concepts (streaming read)
    raw_con_rows: list[tuple[int, str, dict[str, Any]]] = []
    blank_skill_type_count = 0
    con_label_counter: Counter[str] = Counter()
    with (source_dir / "skills_en.csv").open(encoding="utf-8-sig", newline="") as f:
        for idx, row in enumerate(csv.DictReader(f), start=2):
            ext_id = (row.get("conceptUri") or "").strip()
            if not ext_id:
                missing_counts["concept_blank_uri"] += 1
                continue
            raw_skill_type = (row.get("skillType") or "").strip()
            if not raw_skill_type:
                blank_skill_type_count += 1
                missing_counts["concept_blank_skill_type"] += 1
            label = (row.get("preferredLabel") or "").strip()
            if label:
                con_label_counter[label] += 1
            else:
                missing_counts["concept_blank_preferred_label"] += 1
            raw_con_rows.append((idx, ext_id, {
                "provider": "ESCO",
                "release_version": release_version,
                "external_id": ext_id,
                "preferred_label": label,
                "alt_labels": split_multiline_labels(row.get("altLabels")),
                "description": (row.get("description") or "").strip() or None,
                "concept_kind": _map_concept_kind(raw_skill_type),
                "source_concept_type": raw_skill_type or None,
                "reuse_level": (row.get("reuseLevel") or "").strip() or None,
                "source_status": (row.get("status") or "").strip() or None,
                "is_digital_skill": ext_id in digital_uris,
                "source_modified_at": (row.get("modifiedDate") or "").strip() or None,
                "source_attributes": {
                    "conceptType": (row.get("conceptType") or "").strip() or None,
                    "inScheme": (row.get("inScheme") or "").strip() or None,
                    "definition": (row.get("definition") or "").strip() or None,
                    "scopeNote": (row.get("scopeNote") or "").strip() or None,
                    "language": "en",
                },
            }))

    con_map, con_stats = _resolve_entities(
        source_file="skills_en.csv",
        entity_kind="CONCEPT",
        rows=raw_con_rows,
        audit_out=audit_records,
    )
    dup_concept_labels = sum(1 for c in con_label_counter.values() if c > 1)

    # 4. Occupation-skill relationships (streaming read, endpoint validated)
    occ_concept_rels: list[dict[str, Any]] = []
    seen_ocr: set[tuple[str, str]] = set()
    invalid_ocr_endpoints = 0
    dup_ocr_pairs = 0
    source_ocr_rows = 0
    with (source_dir / "occupationSkillRelations_en.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            source_ocr_rows += 1
            occ_uri = (row.get("occupationUri") or "").strip()
            skill_uri = (row.get("skillUri") or "").strip()
            if occ_uri not in occ_map or skill_uri not in con_map:
                invalid_ocr_endpoints += 1
                continue
            pair = (occ_uri, skill_uri)
            if pair in seen_ocr:
                dup_ocr_pairs += 1
                continue
            seen_ocr.add(pair)
            occ_concept_rels.append({
                "provider": "ESCO",
                "release_version": release_version,
                "source_occ_external_id": occ_uri,
                "source_concept_external_id": skill_uri,
                "relation_type": _map_occ_skill_rel_type(row.get("relationType")),
                "onet_importance": None,
                "onet_level": None,
                "source_attributes": {
                    "raw_relation_type": (row.get("relationType") or "").strip() or None,
                    "raw_skill_type": (row.get("skillType") or "").strip() or None,
                    "source_file": "occupationSkillRelations_en.csv",
                },
            })

    # 5. Concept-concept relationships (skill-skill + broaderRelationsSkillPillar)
    concept_rels: list[dict[str, Any]] = []
    seen_ccr: set[tuple[str, str, str]] = set()
    source_skill_skill_rows = 0
    with (source_dir / "skillSkillRelations_en.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            source_skill_skill_rows += 1
            from_uri = (row.get("originalSkillUri") or "").strip()
            to_uri = (row.get("relatedSkillUri") or "").strip()
            rel_type = (row.get("relationType") or "").strip().upper() or "RELATED"
            key = (from_uri, to_uri, rel_type)
            if key in seen_ccr or not from_uri or not to_uri:
                continue
            seen_ccr.add(key)
            concept_rels.append({
                "provider": "ESCO",
                "release_version": release_version,
                "from_concept_external_id": from_uri,
                "to_concept_external_id": to_uri,
                "relation_type": rel_type,
                "source_attributes": {
                    "source_file": "skillSkillRelations_en.csv",
                    "originalSkillType": (row.get("originalSkillType") or "").strip() or None,
                    "relatedSkillType": (row.get("relatedSkillType") or "").strip() or None,
                },
            })

    source_broader_skill_rows = 0
    with (source_dir / "broaderRelationsSkillPillar_en.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            source_broader_skill_rows += 1
            from_uri = (row.get("conceptUri") or "").strip()
            to_uri = (row.get("broaderUri") or "").strip()
            rel_type = "BROADER_THAN"
            key = (from_uri, to_uri, rel_type)
            if key in seen_ccr or not from_uri or not to_uri:
                continue
            seen_ccr.add(key)
            concept_rels.append({
                "provider": "ESCO",
                "release_version": release_version,
                "from_concept_external_id": from_uri,
                "to_concept_external_id": to_uri,
                "relation_type": rel_type,
                "source_attributes": {
                    "source_file": "broaderRelationsSkillPillar_en.csv",
                    "conceptType": (row.get("conceptType") or "").strip() or None,
                    "broaderType": (row.get("broaderType") or "").strip() or None,
                },
            })

    # 6. Occupation hierarchy relationships (separate file for clean provenance)
    occ_hierarchy: list[dict[str, Any]] = []
    source_broader_occ_rows = 0
    with (source_dir / "broaderRelationsOccPillar_en.csv").open(encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            source_broader_occ_rows += 1
            occ_hierarchy.append({
                "provider": "ESCO",
                "release_version": release_version,
                "concept_external_id": (row.get("conceptUri") or "").strip(),
                "broader_external_id": (row.get("broaderUri") or "").strip(),
                "concept_type": (row.get("conceptType") or "").strip() or None,
                "broader_type": (row.get("broaderType") or "").strip() or None,
                "source_file": "broaderRelationsOccPillar_en.csv",
            })

    # Deterministic sort before writing
    occupations_sorted = [occ_map[k] for k in sorted(occ_map)]
    concepts_sorted = [con_map[k] for k in sorted(con_map)]
    ocr_sorted = sorted(occ_concept_rels, key=lambda r: (r["source_occ_external_id"], r["source_concept_external_id"]))
    ccr_sorted = sorted(concept_rels, key=lambda r: (r["from_concept_external_id"], r["to_concept_external_id"], r["relation_type"]))
    occ_hier_sorted = sorted(occ_hierarchy, key=lambda r: (r["concept_external_id"], r["broader_external_id"]))
    audit_sorted = sorted(audit_records, key=lambda r: (r["source_file"], r["source_row_number"], r["external_id"]))

    # Write outputs
    output_dir.mkdir(parents=True, exist_ok=True)
    p_occ = output_dir / "occupations.jsonl"
    p_con = output_dir / "concepts.jsonl"
    p_ocr = output_dir / "occupation_concept_relationships.jsonl"
    p_ccr = output_dir / "concept_concept_relationships.jsonl"
    p_hier = output_dir / "occupation_hierarchy_relationships.jsonl"
    p_audit = output_dir / "raw_duplicate_audit.jsonl"
    p_val = output_dir / "validation_report.json"
    p_manifest = output_dir / "manifest.json"

    counts = {
        "source_occupation_rows": len(raw_occ_rows),
        "canonical_occupations": write_jsonl(p_occ, occupations_sorted),
        "source_concept_rows": len(raw_con_rows),
        "canonical_concepts": write_jsonl(p_con, concepts_sorted),
        "source_occ_concept_rows": source_ocr_rows,
        "occupation_concept_relationships": write_jsonl(p_ocr, ocr_sorted),
        "source_skill_skill_rows": source_skill_skill_rows,
        "source_broader_skill_rows": source_broader_skill_rows,
        "concept_concept_relationships": write_jsonl(p_ccr, ccr_sorted),
        "source_broader_occ_rows": source_broader_occ_rows,
        "occupation_hierarchy_relationships": write_jsonl(p_hier, occ_hier_sorted),
        "digital_skills_collection_entries": len(digital_uris),
        "digital_concepts_matched": sum(1 for c in concepts_sorted if c["is_digital_skill"]),
        "raw_duplicate_audit_records": write_jsonl(p_audit, audit_sorted),
    }

    # Validation checks (WARNING never silently turned into PASS)
    total_meta_groups = occ_stats["metadata_only_duplicate_groups"] + con_stats["metadata_only_duplicate_groups"]
    total_exact_groups = occ_stats["exact_duplicate_groups"] + con_stats["exact_duplicate_groups"]
    total_conflict_groups = occ_stats["conflict_groups"] + con_stats["conflict_groups"]

    if total_conflict_groups > 0:
        report.fail(
            "esco_substantive_conflicts",
            f"Quarantined {total_conflict_groups} UUID group(s) with genuine substantive payload conflicts.",
            occupation_conflict_groups=occ_stats["conflict_groups"],
            concept_conflict_groups=con_stats["conflict_groups"],
        )
    else:
        report.pass_check("esco_substantive_conflicts", "Zero genuine substantive payload conflicts found.")

    if total_meta_groups > 0 or total_exact_groups > 0:
        report.warn(
            "esco_duplicate_uris_resolved",
            f"Resolved {total_exact_groups} exact duplicate group(s) and {total_meta_groups} modifiedDate-only duplicate group(s) deterministically.",
            occupation_exact_groups=occ_stats["exact_duplicate_groups"],
            occupation_metadata_only_groups=occ_stats["metadata_only_duplicate_groups"],
            concept_exact_groups=con_stats["exact_duplicate_groups"],
            concept_metadata_only_groups=con_stats["metadata_only_duplicate_groups"],
        )
    else:
        report.pass_check("esco_duplicate_uris_resolved", "No duplicate occupation or concept URIs found.")

    if blank_skill_type_count > 0:
        report.warn(
            "esco_blank_skill_type",
            f"Preserved {blank_skill_type_count} concept(s) with blank skillType as concept_kind=UNSPECIFIED.",
            count=blank_skill_type_count,
        )
    else:
        report.pass_check("esco_blank_skill_type", "All concepts have a non-blank skillType.")

    if dup_concept_labels > 0:
        report.warn(
            "esco_duplicate_concept_labels",
            f"Preserved {dup_concept_labels} distinct preferredLabel string(s) shared by multiple source rows (never merged by label).",
            duplicate_label_groups=dup_concept_labels,
        )
    else:
        report.pass_check("esco_duplicate_concept_labels", "No duplicate concept preferred labels.")

    if invalid_ocr_endpoints > 0:
        report.fail(
            "esco_ocr_endpoint_integrity",
            f"Found {invalid_ocr_endpoints} occupation-skill relationship(s) referencing missing or quarantined canonical URIs.",
            invalid_count=invalid_ocr_endpoints,
        )
    else:
        report.pass_check(
            "esco_ocr_endpoint_integrity",
            "All occupation-skill relationship endpoints resolve to canonical occupations and concepts.",
            count=counts["occupation_concept_relationships"],
        )

    reconciled = (
        counts["canonical_occupations"]
        + occ_stats["exact_duplicate_rows"]
        + occ_stats["metadata_only_duplicate_rows"]
        + occ_stats["conflict_rows"]
        == counts["source_occupation_rows"]
        and counts["canonical_concepts"]
        + con_stats["exact_duplicate_rows"]
        + con_stats["metadata_only_duplicate_rows"]
        + con_stats["conflict_rows"]
        == counts["source_concept_rows"]
    )
    if reconciled:
        report.pass_check("esco_record_reconciliation", "Source occupation and concept counts reconcile exactly.")
    else:
        report.fail("esco_record_reconciliation", "Source counts do not reconcile with canonical + duplicate/conflict counts.")

    val_dict = report.to_dict()
    p_val.write_text(json.dumps(val_dict, ensure_ascii=False, indent=2, sort_keys=True) + "\n", encoding="utf-8", newline="\n")

    manifest = build_manifest(
        provider="ESCO",
        release_version=release_version,
        source_files=source_files,
        output_files=[p_occ, p_con, p_ocr, p_ccr, p_hier, p_audit, p_val],
        record_counts=counts,
        duplicate_counts={
            "occupation_exact_duplicate_groups": occ_stats["exact_duplicate_groups"],
            "occupation_exact_duplicate_rows": occ_stats["exact_duplicate_rows"],
            "occupation_metadata_only_groups": occ_stats["metadata_only_duplicate_groups"],
            "occupation_metadata_only_rows": occ_stats["metadata_only_duplicate_rows"],
            "concept_exact_duplicate_groups": con_stats["exact_duplicate_groups"],
            "concept_exact_duplicate_rows": con_stats["exact_duplicate_rows"],
            "concept_metadata_only_groups": con_stats["metadata_only_duplicate_groups"],
            "concept_metadata_only_rows": con_stats["metadata_only_duplicate_rows"],
            "concept_duplicate_preferred_labels": dup_concept_labels,
            "occ_concept_duplicate_pairs": dup_ocr_pairs,
        },
        quarantine_counts={
            "occupation_conflict_groups": occ_stats["conflict_groups"],
            "occupation_conflict_rows": occ_stats["conflict_rows"],
            "concept_conflict_groups": con_stats["conflict_groups"],
            "concept_conflict_rows": con_stats["conflict_rows"],
            "invalid_or_missing_timestamps": occ_stats["invalid_or_missing_timestamps"] + con_stats["invalid_or_missing_timestamps"],
        },
        missing_field_counts=dict(missing_counts),
        validation_summary=val_dict,
        extraction_config={
            "scope": "FULL_CORPUS",
            "csv_field_size_limit": 2**31 - 1,
            "merge_by_label": False,
            "duplicate_resolution": "SUBSTANTIVE_HASH_LATEST_UTC",
        },
    )
    write_manifest(p_manifest, manifest)
    return manifest
