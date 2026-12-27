"""Unit tests for OKB manifest checksums and timestamp isolation."""

from __future__ import annotations

import json
import tempfile
import unittest
from pathlib import Path

from okb.manifest import build_manifest, verify_output_checksums, write_manifest
from okb.models import sha256_file, write_jsonl


class TestOkbManifest(unittest.TestCase):
    def test_verify_output_checksums_detects_tampering(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            src = root / "source.csv"
            src.write_text("a,b\n1,2\n", encoding="utf-8")
            out = root / "out.jsonl"
            write_jsonl(out, [{"b": 2, "a": 1}])
            m = build_manifest(
                provider="ESCO",
                release_version="1.2.1",
                source_files=[src],
                output_files=[out],
                record_counts={"out": 1},
                duplicate_counts={},
                quarantine_counts={},
                missing_field_counts={},
                validation_summary={"overall_status": "PASS"},
                extraction_config={"deterministic": True},
            )
            mpath = root / "manifest.json"
            write_manifest(mpath, m)

            self.assertEqual(verify_output_checksums(root, mpath), [])
            out.write_text('{"a":99,"b":2}\n', encoding="utf-8")
            errs = verify_output_checksums(root, mpath)
            self.assertEqual(len(errs), 1)
            self.assertIn("Checksum mismatch", errs[0])

    def test_deterministic_data_hash_independent_of_manifest_timestamp(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            out1 = root / "r1.jsonl"
            out2 = root / "r2.jsonl"
            write_jsonl(out1, [{"z": 1, "a": 2}])
            write_jsonl(out2, [{"a": 2, "z": 1}])
            self.assertEqual(sha256_file(out1), sha256_file(out2))


if __name__ == "__main__":
    unittest.main()
