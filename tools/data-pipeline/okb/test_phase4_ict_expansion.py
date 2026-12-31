import json
import unittest
from pathlib import Path

from okb.phase4_ict_expansion import EXPANSION_CANDIDATES, build_expansion, norm_onet_1_7


class TestPhase4IctExpansion(unittest.TestCase):
    def test_norm_onet_1_7_bounds(self):
        self.assertEqual(norm_onet_1_7(1.0), 0.0)
        self.assertEqual(norm_onet_1_7(4.0), 50.0)
        self.assertEqual(norm_onet_1_7(7.0), 100.0)

    def test_no_duplicate_candidate_codes_or_slugs(self):
        codes = [c for c, _, _ in EXPANSION_CANDIDATES]
        slugs = [s for _, s, _ in EXPANSION_CANDIDATES]
        self.assertEqual(len(codes), len(set(codes)))
        self.assertEqual(len(slugs), len(set(slugs)))

    def test_expansion_bundle_preserves_provenance_and_never_auto_publishes(self):
        raw_occ = Path(__file__).resolve().parents[3] / "local-data" / "01_raw" / "onet" / "occupation_data.csv"
        if not raw_occ.exists():
            self.skipTest("local-data O*NET raw files not present")
        res = build_expansion()
        summary = res["summary"]
        self.assertEqual(summary["existing_active_careers_preserved"], 12)
        self.assertEqual(summary["new_career_candidates"], 26)
        self.assertEqual(summary["missing_source_codes"], [])
        self.assertEqual(summary["riasec_profiles_complete_6_of_6"], 26)
        self.assertEqual(summary["auto_published_count"], 0)
        for cand in res["candidates"]:
            self.assertEqual(cand["review_status"], "PENDING_REVIEW")
            self.assertEqual(cand["source_scale_riasec"], "ONET_1_7")
            for sk in cand["source_skills"]:
                self.assertIsNone(sk["skillpilot_required_level"])
                self.assertIsNone(sk["skillpilot_is_essential"])
                self.assertEqual(sk["review_status"], "PENDING_REVIEW")


if __name__ == "__main__":
    unittest.main()
