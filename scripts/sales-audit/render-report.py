#!/usr/bin/env python3
"""Prints a sales note consistency audit report in a readable way.

Usage:
  render-report.py <report.json>            human readable report
  render-report.py <report.json> --counts   one line with the counts of the report
"""

import json
import sys
from pathlib import Path


def load(path):
    return json.loads(Path(path).read_text(encoding="utf-8"))


def print_discrepancy(discrepancy, indent="      "):
    scope = discrepancy.get("scope") or "-"
    line = discrepancy.get("lineNumber")
    where = f"{scope} línea {line}" if line is not None else f"{scope} cabecera"
    field = discrepancy.get("field") or "-"
    expected = discrepancy.get("expectedValue")
    actual = discrepancy.get("actualValue")
    values = "-"
    if expected is not None or actual is not None:
        values = f"esperado {expected} / real {actual}"
    print(
        f"{indent}{discrepancy.get('severity', '-'):7} {discrepancy.get('code', '-'):24} "
        f"{where:22} {field:12} {values}"
    )


def print_results(results, title):
    print(f"  {title}")
    for result in results:
        discrepancies = result.get("discrepancies") or []
        count = len(discrepancies)
        print(
            f"    {result.get('documentKey', '-')}: "
            + ("sin discrepancias" if count == 0 else f"{count} discrepancia(s)")
        )
        for discrepancy in discrepancies:
            print_discrepancy(discrepancy)


def print_report(report):
    if "results" in report:
        print(f"  rango auditado: {report.get('from')} .. {report.get('to')}")
        print_results(report.get("results") or [], "albaranes enviados por Datom:")
        unexpected = report.get("unexpectedInErp") or []
        print(f"  albaranes que el ERP tiene y Datom no envió: {len(unexpected)}")
        for discrepancy in unexpected:
            print_discrepancy(discrepancy, indent="      ")
    else:
        print_results([report], "albarán auditado:")


def counts(report):
    codes = {}
    total = 0
    results = report.get("results") if "results" in report else [report]
    for result in results:
        for discrepancy in result.get("discrepancies") or []:
            total += 1
            code = discrepancy.get("code", "?")
            codes[code] = codes.get(code, 0) + 1
    unexpected = report.get("unexpectedInErp") or []
    for discrepancy in unexpected:
        total += 1
        code = discrepancy.get("code", "?")
        codes[code] = codes.get(code, 0) + 1
    summary = ",".join(f"{code}:{count}" for code, count in sorted(codes.items()))
    print(f"total={total} unexpected={len(unexpected)} codes={summary}")


def main():
    if len(sys.argv) < 2:
        print("usage: render-report.py <report.json> [--counts]", file=sys.stderr)
        return 2
    report = load(sys.argv[1])
    if "--counts" in sys.argv:
        counts(report)
    else:
        print_report(report)
    return 0


if __name__ == "__main__":
    sys.exit(main())
