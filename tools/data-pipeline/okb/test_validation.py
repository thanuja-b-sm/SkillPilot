"""Unit tests for OKB validation reporting and strict decimal parsing."""

from __future__ import annotations

import unittest

from okb.models import parse_decimal_strict
from okb.validation import ValidationReport


class TestOkbValidation(unittest.TestCase):
    def test_warning_never_converts_to_pass(self) -> None:
        r = ValidationReport("ESCO", "1.2.1")
        r.pass_check("a", "ok")
        r.warn("b", "blank skillType preserved")
        self.assertEqual(r.overall_status, "WARNING")
        self.assertEqual(r.to_dict()["counts"]["WARNING"], 1)

    def test_fail_overrides_warning(self) -> None:
        r = ValidationReport("ONET", "31.1")
        r.warn("a", "minor")
        r.fail("b", "broken fk")
        self.assertEqual(r.overall_status, "FAIL")

    def test_parse_decimal_strict_distinguishes_missing_zero_invalid(self) -> None:
        self.assertEqual(parse_decimal_strict(""), (None, "MISSING"))
        self.assertEqual(parse_decimal_strict("*"), (None, "MISSING"))
        self.assertEqual(parse_decimal_strict("0"), ("0", "ZERO"))
        self.assertEqual(parse_decimal_strict("0.00"), ("0.00", "ZERO"))
        self.assertEqual(parse_decimal_strict("4.25"), ("4.25", "VALID"))
        self.assertEqual(parse_decimal_strict("abc"), (None, "INVALID"))


if __name__ == "__main__":
    unittest.main()
