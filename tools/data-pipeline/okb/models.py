"""Deterministic hashing, serialization, and schema helpers for OKB outputs."""

from __future__ import annotations

import hashlib
import json
from pathlib import Path
from typing import Any, Iterable


def canonical_json(data: Any) -> str:
    """Serialize data deterministically (UTF-8, sorted keys, compact separators)."""
    return json.dumps(data, ensure_ascii=False, sort_keys=True, separators=(",", ":"))


def sha256_text(text: str) -> str:
    return hashlib.sha256(text.encode("utf-8")).hexdigest().upper()


def sha256_file(path: Path, chunk_size: int = 1024 * 1024) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        while True:
            chunk = handle.read(chunk_size)
            if not chunk:
                break
            digest.update(chunk)
    return digest.hexdigest().upper()


def payload_sha256(record: dict[str, Any]) -> str:
    return sha256_text(canonical_json(record))


def write_jsonl(path: Path, rows: Iterable[dict[str, Any]]) -> int:
    """Write deterministic UTF-8 JSONL with LF line endings and return row count."""
    path.parent.mkdir(parents=True, exist_ok=True)
    count = 0
    with path.open("w", encoding="utf-8", newline="\n") as handle:
        for row in rows:
            handle.write(canonical_json(row))
            handle.write("\n")
            count += 1
    return count


def split_multiline_labels(raw: str | None) -> list[str]:
    """Split ESCO altLabels/hiddenLabels deterministically without losing distinct labels."""
    if not raw:
        return []
    seen: set[str] = set()
    out: list[str] = []
    for line in raw.replace("\r\n", "\n").replace("\r", "\n").split("\n"):
        cleaned = line.strip()
        if cleaned and cleaned not in seen:
            seen.add(cleaned)
            out.append(cleaned)
    return sorted(out)


def parse_decimal_strict(raw: str | None) -> tuple[str | None, str]:
    """
    Distinguish missing/blank, invalid, zero, and valid numeric values.
    Returns (normalized_string_or_None, status) where status in:
      'VALID', 'ZERO', 'MISSING', 'INVALID'.
    """
    if raw is None:
        return None, "MISSING"
    text = raw.strip()
    if text == "" or text.upper() in {"N/A", "NA", "NULL", "NONE", "-", "*"}:
        return None, "MISSING"
    try:
        value = float(text)
    except ValueError:
        return None, "INVALID"
    if value == 0.0:
        return text, "ZERO"
    return text, "VALID"
