#!/usr/bin/env python3
"""Prints a purchase note consistency audit report in a readable way.

The report has two kinds of element and they do not share the same shape:
  - a discrepancy of an audited note: scope, lineNumber, type, field,
    expectedValue, actualValue and severity;
  - a finding of the notes the external ERP holds in the audited window and that
    Datom did not send: it is not a discrepancy (no column is compared), so it
    carries type (the discrepancy code), documentKey and the columns of the
    header the ERP holds.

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
    if scope == "-" and discrepancy.get("type") is not None:
        # A finding of unexpectedInErp: it is a document, not a header or a line.
        where = "documento"
    elif line is not None:
        where = f"{scope} línea {line}"
    else:
        where = f"{scope} cabecera"
    field = discrepancy.get("field") or "-"
    expected = discrepancy.get("expectedValue")
    actual = discrepancy.get("actualValue")
    values = "-"
    if expected is not None or actual is not None:
        values = f"esperado {expected} / real {actual}"
    code = code_of(discrepancy, "-")
    print(
        f"{indent}{discrepancy.get('severity', '-'):7} {code:24} "
        f"{where:22} {field:12} {values}"
    )
    header = header_of(discrepancy)
    if header:
        print(f"{indent}{'':7} {'':24} {'':22} {'':12} {header}")


def header_of(finding):
    """The header columns the external ERP holds, only in a finding of unexpectedInErp."""
    if finding.get("scope") is not None or "CAN" not in finding:
        return None
    return (
        f"CAN {finding.get('CAN')} · EJEALB {finding.get('EJEALB')} · "
        f"NUMALB {finding.get('NUMALB')} · FECALB {finding.get('FECALB')} · "
        f"CODPRO {finding.get('CODPRO')} · TOTFAC {finding.get('TOTFAC')}"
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
    if "reports" in report:
        print(f"  rango auditado: {report.get('startDate')} .. {report.get('endDate')}")
        print_results(report.get("reports") or [], "albaranes enviados por Datom:")
        unexpected = report.get("unexpectedInErp") or []
        print(f"  albaranes que el ERP tiene y Datom no envió: {len(unexpected)}")
        for finding in unexpected:
            print_discrepancy(finding, indent="      ")
    else:
        print_results([report], "albarán auditado:")


def code_of(element, default="?"):
    # A discrepancy of a note carries "type"; a finding of unexpectedInErp carries "type" too.
    return element.get("type") or element.get("code") or default


def counts(report):
    codes = {}
    total = 0
    results = report.get("reports") if "reports" in report else [report]
    for result in results:
        for discrepancy in result.get("discrepancies") or []:
            total += 1
            code = code_of(discrepancy)
            codes[code] = codes.get(code, 0) + 1
    unexpected = report.get("unexpectedInErp") or []
    for finding in unexpected:
        total += 1
        code = code_of(finding)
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
