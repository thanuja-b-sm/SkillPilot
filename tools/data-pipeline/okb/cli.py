"""CLI entrypoint for SkillPilot OKB extractors."""

from __future__ import annotations

import argparse
import json

from .esco_extractor import extract_esco
from .onet_extractor import extract_onet


def main() -> int:
    parser = argparse.ArgumentParser(description="SkillPilot OKB deterministic extractor (Stage B)")
    parser.add_argument("target", choices=["esco", "onet", "all"], help="Dataset to extract")
    args = parser.parse_args()

    results = {}
    if args.target in {"esco", "all"}:
        m = extract_esco()
        results["esco"] = {
            "overall_status": m["validation_summary"]["overall_status"],
            "record_counts": m["record_counts"],
        }
    if args.target in {"onet", "all"}:
        m = extract_onet()
        results["onet"] = {
            "overall_status": m["validation_summary"]["overall_status"],
            "record_counts": m["record_counts"],
        }
    print(json.dumps(results, indent=2, sort_keys=True))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
