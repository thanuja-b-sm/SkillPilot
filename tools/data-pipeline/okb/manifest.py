"""Manifest generation and verification with timestamp-isolated data hashes."""

from __future__ import annotations

import json
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from .config import EXTRACTOR_VERSION
from .models import sha256_file


def build_manifest(
    *,
    provider: str,
    release_version: str,
    source_files: list[Path],
    output_files: list[Path],
    record_counts: dict[str, int],
    duplicate_counts: dict[str, int],
    quarantine_counts: dict[str, int],
    missing_field_counts: dict[str, int],
    validation_summary: dict[str, Any],
    extraction_config: dict[str, Any],
) -> dict[str, Any]:
    """Build a release manifest. Timestamps live ONLY in the manifest, never in data files."""
    sources = [
        {"filename": p.name, "size_bytes": p.stat().st_size, "sha256": sha256_file(p)}
        for p in sorted(source_files, key=lambda x: x.name)
    ]
    outputs = [
        {"filename": p.name, "size_bytes": p.stat().st_size, "sha256": sha256_file(p)}
        for p in sorted(output_files, key=lambda x: x.name)
    ]
    return {
        "provider": provider,
        "release_version": release_version,
        "extractor_version": EXTRACTOR_VERSION,
        "extracted_at_utc": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "source_files": sources,
        "output_files": outputs,
        "record_counts": dict(sorted(record_counts.items())),
        "duplicate_counts": dict(sorted(duplicate_counts.items())),
        "quarantine_counts": dict(sorted(quarantine_counts.items())),
        "missing_field_counts": dict(sorted(missing_field_counts.items())),
        "validation_summary": validation_summary,
        "extraction_config": dict(sorted(extraction_config.items())),
    }


def write_manifest(path: Path, manifest: dict[str, Any]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2, sort_keys=True) + "\n",
        encoding="utf-8",
        newline="\n",
    )


def verify_output_checksums(output_dir: Path, manifest_path: Path) -> list[str]:
    """Verify every output file listed in manifest matches its recorded SHA-256."""
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    errors: list[str] = []
    for entry in manifest.get("output_files", []):
        target = output_dir / entry["filename"]
        if not target.exists():
            errors.append(f"Missing output file: {target.name}")
            continue
        actual = sha256_file(target)
        if actual != entry["sha256"]:
            errors.append(f"Checksum mismatch for {target.name}: expected {entry['sha256']}, got {actual}")
    return errors
