"""Synthetic unit tests for O*NET 31.1 extractor."""

from __future__ import annotations

import csv
import json
import tempfile
import unittest
from pathlib import Path

from okb.models import sha256_file
from okb.onet_extractor import extract_onet


def _write_csv(path: Path, headers: list[str], rows: list[list[str]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="") as f:
        w = csv.writer(f)
        w.writerow(headers)
        w.writerows(rows)


def _create_synthetic_onet(src: Path) -> None:
    _write_csv(src / "occupation_data.csv", ["O*NET-SOC Code", "Title", "Description"], [
        ["15-1252.00", "Software Developers", "Develop software."],
        ["15-1299.00", "Computer Occupations, All Other", "Catch-all with no ratings."],
    ])
    _write_csv(src / "job_titles.csv", ["O*NET-SOC Code", "Title", "Job Title", "Short Title", "Source(s)"], [
        ["15-1252.00", "Software Developers", "Backend Engineer", "", "1"],
    ])
    _write_csv(src / "job_zones.csv", ["O*NET-SOC Code", "Title", "Job Zone", "Date", "Domain Source"], [
        ["15-1252.00", "Software Developers", "4", "08/2025", "Analyst"],
    ])
    rating_hdr = ["O*NET-SOC Code", "Title", "Element ID", "Element Name", "Scale ID", "Scale Name", "Data Value", "N", "Standard Error", "Lower CI Bound", "Upper CI Bound", "Recommend Suppress", "Not Relevant", "Date", "Domain Source"]
    _write_csv(src / "essential_skills.csv", rating_hdr, [
        ["15-1252.00", "Software Developers", "2.B.1.a", "Programming", "IM", "Importance", "4.50", "20", "0.1", "4.3", "4.7", "N", "N", "08/2025", "Analyst"],
        ["15-1252.00", "Software Developers", "2.B.1.a", "Programming", "LV", "Level", "5.25", "20", "0.1", "5.0", "5.5", "N", "N", "08/2025", "Analyst"],
    ])
    _write_csv(src / "knowledge.csv", rating_hdr, [
        ["15-1252.00", "Software Developers", "2.C.3.a", "Computers", "IM", "Importance", "4.80", "20", "0.1", "4.6", "5.0", "N", "N", "08/2025", "Analyst"],
    ])
    _write_csv(src / "abilities.csv", rating_hdr, [])
    _write_csv(src / "work_activities.csv", rating_hdr, [])
    _write_csv(src / "work_context.csv", ["O*NET-SOC Code", "Title", "Element ID", "Element Name", "Scale ID", "Scale Name", "Category", "Data Value", "N", "Standard Error", "Lower CI Bound", "Upper CI Bound", "Recommend Suppress", "Not Relevant", "Date", "Domain Source"], [])
    _write_csv(src / "software_skills.csv", ["O*NET-SOC Code", "Title", "Workplace Example", "Element ID", "Element Name", "Hot Technology", "In Demand"], [
        ["15-1252.00", "Software Developers", "Python", "43232402", "Dev software", "Y", "Y"],
    ])
    _write_csv(src / "career_interest_types.csv", ["O*NET-SOC Code", "Title", "Element ID", "Element Name", "Scale ID", "Scale Name", "Data Value", "Date", "Domain Source"], [
        ["15-1252.00", "Software Developers", "1.B.1.a", "Realistic", "OI", "Occupational Interests", "2.10", "02/2026", "ML"],
        ["15-1252.00", "Software Developers", "1.B.1.b", "Investigative", "OI", "Occupational Interests", "6.20", "02/2026", "ML"],
        ["15-1252.00", "Software Developers", "1.B.1.c", "Artistic", "OI", "Occupational Interests", "3.00", "02/2026", "ML"],
        ["15-1252.00", "Software Developers", "1.B.1.d", "Social", "OI", "Occupational Interests", "1.50", "02/2026", "ML"],
        ["15-1252.00", "Software Developers", "1.B.1.e", "Enterprising", "OI", "Occupational Interests", "2.40", "02/2026", "ML"],
        ["15-1252.00", "Software Developers", "1.B.1.f", "Conventional", "OI", "Occupational Interests", "4.80", "02/2026", "ML"],
    ])


class TestOnetExtractor(unittest.TestCase):
    def test_preserves_scales_riasec_missing_catchall_and_determinism(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            src = root / "src"
            out1 = root / "out1"
            out2 = root / "out2"
            _create_synthetic_onet(src)

            m1 = extract_onet(src, out1, "31.1-test")
            m2 = extract_onet(src, out2, "31.1-test")

            self.assertEqual(m1["record_counts"]["occupations"], 2)
            self.assertEqual(m1["record_counts"]["core_ict_occupations"], 2)
            self.assertEqual(m1["record_counts"]["core_ict_complete_four_areas"], 1)
            self.assertEqual(m1["validation_summary"]["overall_status"], "WARNING")

            # Catch-all occupation flagged honestly without fabricated content
            occs = [json.loads(line) for line in (out1 / "occupations.jsonl").read_text(encoding="utf-8").splitlines()]
            catchall = [o for o in occs if o["external_id"] == "15-1299.00"][0]
            self.assertEqual(catchall["missing_data_areas"], ["INTERESTS", "ESSENTIAL_SKILL", "KNOWLEDGE", "SOFTWARE_SKILL"])

            # IM and LV preserved verbatim (not converted to 0-5)
            rels = [json.loads(line) for line in (out1 / "occupation_concept_relationships.jsonl").read_text(encoding="utf-8").splitlines()]
            prog = [r for r in rels if r["source_concept_external_id"] == "2.B.1.a"][0]
            self.assertEqual(prog["onet_importance"], "4.50")
            self.assertEqual(prog["onet_level"], "5.25")

            # Verbatim RIASEC profile preserved
            riasec = json.loads((out1 / "source_riasec_profiles.jsonl").read_text(encoding="utf-8").splitlines()[0])
            self.assertEqual(riasec["i_score"], "6.20")
            self.assertEqual(riasec["domain_source"], "ML")

            # Identical hashes across two runs
            for fname in ("occupations.jsonl", "concepts.jsonl", "occupation_concept_relationships.jsonl", "source_riasec_profiles.jsonl"):
                self.assertEqual(sha256_file(out1 / fname), sha256_file(out2 / fname))


if __name__ == "__main__":
    unittest.main()
