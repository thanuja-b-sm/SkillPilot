"""Synthetic unit tests for ESCO v1.2.1 extractor and substantive-hash duplicate resolution."""

from __future__ import annotations

import csv
import json
import tempfile
import unittest
from pathlib import Path

from okb.esco_extractor import _resolve_entities, extract_esco
from okb.models import sha256_file

ALLOWED_DB_STATUSES = {"PENDING", "CANONICALIZED", "IDENTICAL_DUPLICATE", "CONFLICT_QUARANTINED"}

OCC_HEADERS = [
    "conceptType", "conceptUri", "iscoGroup", "preferredLabel", "altLabels",
    "hiddenLabels", "status", "modifiedDate", "regulatedProfessionNote",
    "scopeNote", "definition", "inScheme", "description", "code", "naceCode",
]


def _write_csv(path: Path, headers: list[str], rows: list[list[str]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="") as f:
        w = csv.writer(f)
        w.writerow(headers)
        w.writerows(rows)


def _create_base_esco(src: Path, occ_rows: list[list[str]], rel_rows: list[list[str]]) -> None:
    _write_csv(src / "occupations_en.csv", OCC_HEADERS, occ_rows)
    _write_csv(
        src / "skills_en.csv",
        ["conceptType", "conceptUri", "skillType", "reuseLevel", "preferredLabel", "altLabels", "hiddenLabels", "status", "modifiedDate", "scopeNote", "definition", "inScheme", "description"],
        [
            ["Skill", "urn:sk:1", "skill/competence", "sector-specific", "Python", "", "", "released", "2025-12-01T00:00:00Z", "", "", "sk", "Python lang"],
            ["Skill", "urn:sk:2", "", "cross-sector", "Python", "", "", "released", "2025-12-01T00:00:00Z", "", "", "sk", "Blank skillType"],
        ],
    )
    _write_csv(src / "occupationSkillRelations_en.csv", ["occupationUri", "occupationLabel", "relationType", "skillType", "skillUri", "skillLabel"], rel_rows)
    _write_csv(src / "skillSkillRelations_en.csv", ["originalSkillUri", "originalSkillType", "relationType", "relatedSkillType", "relatedSkillUri"], [["urn:sk:1", "skill", "optional", "skill", "urn:sk:2"]])
    _write_csv(src / "broaderRelationsOccPillar_en.csv", ["conceptType", "conceptUri", "conceptLabel", "broaderType", "broaderUri", "broaderLabel"], [])
    _write_csv(src / "broaderRelationsSkillPillar_en.csv", ["conceptType", "conceptUri", "conceptLabel", "broaderType", "broaderUri", "broaderLabel"], [])
    _write_csv(src / "digitalSkillsCollection_en.csv", ["conceptType", "conceptUri", "preferredLabel", "status", "skillType", "reuseLevel", "altLabels", "description", "broaderConceptUri", "broaderConceptPT"], [["Skill", "urn:sk:1", "Python", "released", "skill/competence", "sector-specific", "", "", "", ""]])
    _write_csv(src / "ISCOGroups_en.csv", ["conceptType", "conceptUri", "code", "preferredLabel", "status", "altLabels", "inScheme", "description"], [])


class TestEscoExtractor(unittest.TestCase):
    def test_exact_and_metadata_only_duplicates_latest_wins_and_large_field(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            src = root / "src"
            out1 = root / "out1"
            out2 = root / "out2"
            big_desc = "X" * 200_000  # exceeds Python default 131,072 CSV field limit
            occ_rows = [
                # Older timestamp first, newer second -> newer MUST win
                ["Occupation", "urn:occ:meta", "2512", "Software dev", "Dev\nCoder", "", "released", "2025-07-31T09:38:59.122Z", "", "", "", "occ", big_desc, "2512.1", ""],
                ["Occupation", "urn:occ:meta", "2512", "Software dev", "Dev\nCoder", "", "released", "2025-11-26T10:02:16.164Z", "", "", "", "occ", big_desc, "2512.1", ""],
                # Exact duplicate pair
                ["Occupation", "urn:occ:exact", "2512", "QA Engineer", "", "", "released", "2025-08-01T00:00:00Z", "", "", "", "occ", "Tests", "2512.2", ""],
                ["Occupation", "urn:occ:exact", "2512", "QA Engineer", "", "", "released", "2025-08-01T00:00:00Z", "", "", "", "occ", "Tests", "2512.2", ""],
            ]
            rel_rows = [
                ["urn:occ:meta", "Software dev", "essential", "skill/competence", "urn:sk:1", "Python"],
                ["urn:occ:exact", "QA Engineer", "optional", "", "urn:sk:2", "Python"],
            ]
            _create_base_esco(src, occ_rows, rel_rows)

            m1 = extract_esco(src, out1, "1.2.1-test")
            m2 = extract_esco(src, out2, "1.2.1-test")

            self.assertEqual(m1["record_counts"]["canonical_occupations"], 2)
            self.assertEqual(m1["duplicate_counts"]["occupation_metadata_only_groups"], 1)
            self.assertEqual(m1["duplicate_counts"]["occupation_exact_duplicate_groups"], 1)
            self.assertEqual(m1["quarantine_counts"]["occupation_conflict_groups"], 0)
            self.assertEqual(m1["missing_field_counts"]["concept_blank_skill_type"], 1)
            self.assertEqual(m1["record_counts"]["occupation_concept_relationships"], 2)
            self.assertEqual(m1["validation_summary"]["overall_status"], "WARNING")

            occs = {o["external_id"]: o for o in (json.loads(l) for l in (out1 / "occupations.jsonl").read_text(encoding="utf-8").splitlines())}
            self.assertEqual(occs["urn:occ:meta"]["source_modified_at"], "2025-11-26T10:02:16.164Z")

            audits = [json.loads(l) for l in (out1 / "raw_duplicate_audit.jsonl").read_text(encoding="utf-8").splitlines()]
            self.assertEqual(len(audits), 2)
            for a in audits:
                self.assertIn(a["resolution_status"], ALLOWED_DB_STATUSES)
                self.assertEqual(a["resolution_status"], "IDENTICAL_DUPLICATE")
            meta_audit = [a for a in audits if a["external_id"] == "urn:occ:meta"][0]
            self.assertIn("modifiedDate-only difference", meta_audit["resolution_rationale"])
            self.assertEqual(meta_audit["selected_canonical_source_row"], 3)

            for fname in ("occupations.jsonl", "concepts.jsonl", "occupation_concept_relationships.jsonl", "raw_duplicate_audit.jsonl"):
                self.assertEqual(sha256_file(out1 / fname), sha256_file(out2 / fname))

    def test_substantive_conflict_quarantines_entire_uuid_group(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            src = Path(tmp) / "src"
            out = Path(tmp) / "out"
            occ_rows = [
                ["Occupation", "urn:occ:conflict", "2512", "Label A", "", "", "released", "2025-07-31T00:00:00Z", "", "", "", "occ", "Desc A", "2512.1", ""],
                ["Occupation", "urn:occ:conflict", "2512", "Label B", "", "", "released", "2025-11-26T00:00:00Z", "", "", "", "occ", "Desc B", "2512.1", ""],
            ]
            rel_rows = [["urn:occ:conflict", "Label A", "essential", "skill/competence", "urn:sk:1", "Python"]]
            _create_base_esco(src, occ_rows, rel_rows)

            m = extract_esco(src, out, "1.2.1-test")
            self.assertEqual(m["record_counts"]["canonical_occupations"], 0)
            self.assertEqual(m["quarantine_counts"]["occupation_conflict_groups"], 1)
            self.assertEqual(m["quarantine_counts"]["occupation_conflict_rows"], 2)
            self.assertEqual(m["validation_summary"]["overall_status"], "FAIL")

            audits = [json.loads(l) for l in (out / "raw_duplicate_audit.jsonl").read_text(encoding="utf-8").splitlines()]
            self.assertEqual(len(audits), 2)
            for a in audits:
                self.assertEqual(a["resolution_status"], "CONFLICT_QUARANTINED")
                self.assertIsNone(a["selected_canonical_source_row"])
                self.assertIn(a["resolution_status"], ALLOWED_DB_STATUSES)

    def test_timestamp_edge_cases_and_row_order_independence(self) -> None:
        base = {"preferred_label": "SQL", "description": "Query lang"}
        rows_forward = [
            (1, "urn:ts:1", {**base, "source_modified_at": "NOT-A-DATE"}),
            (2, "urn:ts:1", {**base, "source_modified_at": None}),
            (3, "urn:ts:1", {**base, "source_modified_at": "2025-07-01T10:00:00Z"}),
            (4, "urn:ts:1", {**base, "source_modified_at": "2025-07-01T12:00:00+02:00"}),  # equal UTC to row 3
        ]
        rows_reversed = list(reversed(rows_forward))

        a1: list[dict] = []
        a2: list[dict] = []
        c1, s1 = _resolve_entities(source_file="s.csv", entity_kind="CONCEPT", rows=rows_forward, audit_out=a1)
        c2, s2 = _resolve_entities(source_file="s.csv", entity_kind="CONCEPT", rows=rows_reversed, audit_out=a2)

        # Winner MUST be identical regardless of input row order
        self.assertEqual(c1["urn:ts:1"]["payload_sha256"], c2["urn:ts:1"]["payload_sha256"])
        # Invalid/missing timestamps NEVER beat valid timestamps
        self.assertIn("2025-07-01", c1["urn:ts:1"]["source_modified_at"])
        self.assertEqual(s1["invalid_or_missing_timestamps"], 2)
        self.assertEqual(s1, s2)
        # All audit statuses DB-compatible
        for a in a1:
            self.assertIn(a["resolution_status"], ALLOWED_DB_STATUSES)

    def test_missing_source_file_raises(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            with self.assertRaises(FileNotFoundError):
                extract_esco(Path(tmp), Path(tmp) / "out", "1.2.1")


if __name__ == "__main__":
    unittest.main()
