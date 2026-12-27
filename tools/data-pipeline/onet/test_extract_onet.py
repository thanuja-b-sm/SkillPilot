#!/usr/bin/env python3
"""Unit tests for deterministic O*NET 31.1 preprocessing pipeline."""

import tempfile
import unittest
from pathlib import Path

from extract_onet import (
    CAREER_MAPPINGS,
    is_valid_soc,
    run_pipeline,
    sha256_file,
    validate_headers,
)


class TestOnetPipeline(unittest.TestCase):
    def test_soc_validation(self) -> None:
        self.assertTrue(is_valid_soc("15-1252.00"))
        self.assertTrue(is_valid_soc("15-2051.01"))
        self.assertFalse(is_valid_soc("15-1252"))
        self.assertFalse(is_valid_soc("BAD-CODE"))
        self.assertFalse(is_valid_soc(""))

    def test_header_validation_rejects_missing_columns(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp) / "bad.csv"
            p.write_text("O*NET-SOC Code,Title\n15-1252.00,Software Developers\n", encoding="utf-8")
            with self.assertRaises(ValueError):
                validate_headers(p, ["O*NET-SOC Code", "Title", "Description"])

    def test_all_twelve_careers_have_documented_mapping(self) -> None:
        self.assertEqual(len(CAREER_MAPPINGS), 12)
        primary = [m for m in CAREER_MAPPINGS if m["demo_scope"] == "PRIMARY_DEMO"]
        retained = [m for m in CAREER_MAPPINGS if m["demo_scope"] == "RETAINED_OUT_OF_SCOPE"]
        self.assertEqual(len(primary), 10)
        self.assertEqual(len(retained), 2)
        for m in CAREER_MAPPINGS:
            self.assertTrue(m["rationale"])
            self.assertTrue(m["onet_codes"])
            for code in m["onet_codes"]:
                self.assertTrue(is_valid_soc(code), f"Invalid SOC {code} on {m['career_id']}")
        # Ensure V26 Bioinformatics Technicians error is gone
        mle = next(m for m in CAREER_MAPPINGS if m["career_id"] == "machine-learning-engineer")
        self.assertNotIn("15-2099.01", mle["onet_codes"])

    def test_pipeline_is_deterministic_on_real_release(self) -> None:
        repo_root = Path(__file__).resolve().parents[3]
        raw_dir = repo_root / "local-data" / "01_raw" / "onet"
        if not raw_dir.exists():
            self.skipTest("local-data/01_raw/onet not present")
        m1 = run_pipeline(repo_root)
        csv_path = repo_root / "local-data" / "05_import_ready" / "onet" / "onet_31_1_occupations.csv"
        h1 = sha256_file(csv_path)
        m2 = run_pipeline(repo_root)
        h2 = sha256_file(csv_path)
        self.assertEqual(h1, h2)
        self.assertEqual(m1["outputs"], m2["outputs"])
        self.assertEqual(m1["counts"]["essential_skill_suppressed_rows"] >= 0, True)


if __name__ == "__main__":
    unittest.main()
