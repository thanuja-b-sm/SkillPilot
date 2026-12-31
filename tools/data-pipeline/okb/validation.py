"""Structured PASS / WARNING / FAIL validation reporting for OKB extractors."""

from __future__ import annotations

from dataclasses import asdict, dataclass, field
from typing import Any


@dataclass
class ValidationCheck:
    name: str
    status: str  # PASS | WARNING | FAIL
    message: str
    details: dict[str, Any] = field(default_factory=dict)


class ValidationReport:
    """Collects validation checks without ever silently converting WARNING into PASS."""

    def __init__(self, provider: str, release_version: str) -> None:
        self.provider = provider
        self.release_version = release_version
        self.checks: list[ValidationCheck] = []

    def add(self, name: str, status: str, message: str, **details: Any) -> None:
        if status not in {"PASS", "WARNING", "FAIL"}:
            raise ValueError(f"Invalid validation status: {status}")
        self.checks.append(ValidationCheck(name=name, status=status, message=message, details=details))

    def pass_check(self, name: str, message: str, **details: Any) -> None:
        self.add(name, "PASS", message, **details)

    def warn(self, name: str, message: str, **details: Any) -> None:
        self.add(name, "WARNING", message, **details)

    def fail(self, name: str, message: str, **details: Any) -> None:
        self.add(name, "FAIL", message, **details)

    @property
    def overall_status(self) -> str:
        statuses = {c.status for c in self.checks}
        if "FAIL" in statuses:
            return "FAIL"
        if "WARNING" in statuses:
            return "WARNING"
        return "PASS"

    def to_dict(self) -> dict[str, Any]:
        counts = {"PASS": 0, "WARNING": 0, "FAIL": 0}
        for c in self.checks:
            counts[c.status] += 1
        return {
            "provider": self.provider,
            "release_version": self.release_version,
            "overall_status": self.overall_status,
            "counts": counts,
            "checks": [asdict(c) for c in self.checks],
        }
