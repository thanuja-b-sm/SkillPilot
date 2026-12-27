#!/usr/bin/env python3
"""Unit tests for deterministic BLS May 2025 OEWS & 2025–2035 Projections pipeline."""

import unittest
from pathlib import Path

from extract_bls import normalize_soc6, parse_number, run_pipeline, sha256_file


class TestBlsPipeline(unittest.TestCase):
    def test_parse_number_preserves_suppressed_as_none(self) -> None:
        self.assertIsNone(parse_number(None))
        self.assertIsNone(parse_number(""))
        self.assertIsNone(parse_number("*"))
        self.assertIsNone(parse_number("**"))
        self.assertIsNone(parse_number("#"))
        self.assertIsNone(parse_number("—"))
        self.assertEqual(parse_number("130,160"), 130160.0)
        self.assertEqual(parse_number(17.9), 17.9)

    def test_soc6_normalization(self) -> None:
        self.assertEqual(normalize_soc6("15-1252"), "15-1252")
        self.assertEqual(normalize_soc6("15-1252.00"), "")
        self.assertEqual(normalize_soc6("BAD"), "")

    def test_pipeline_is_deterministic_on_real_releases(self) -> None:
        repo_root = Path(__file__).resolve().parents[3]
        raw_oews = repo_root / "local-data" / "01_raw" / "bls" / "oews_2025_may" / "national_M2025_dl.xlsx"
        if not raw_oews.exists():
            self.skipTest("local-data BLS raw files not present")
        m1 = run_pipeline(repo_root)
        p_oews = repo_root / "local-data" / "05_import_ready" / "bls" / "bls_oews_may_2025.csv"
        p_proj = repo_root / "local-data" / "05_import_ready" / "bls" / "bls_projections_2025_2035.csv"
        h1 = (sha256_file(p_oews), sha256_file(p_proj))
        m2 = run_pipeline(repo_root)
        h2 = (sha256_file(p_oews), sha256_file(p_proj))
        self.assertEqual(h1, h2)
        self.assertEqual(m1["outputs"], m2["outputs"])
        self.assertGreater(m1["counts"]["oews_import_ready_rows"], 0)
        self.assertGreater(m1["counts"]["projections_import_ready_rows"], 0)


if __name__ == "__main__":
    unittest.main()
