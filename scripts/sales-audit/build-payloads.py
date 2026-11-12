#!/usr/bin/env python3
"""Builds the audit payloads of the RF-7d consistency audit.

It reads the canonical sales note payloads (copied verbatim from
docs/design/sales/sales-note-postman-payloads.md) and writes, in the output
directory:

  note-9101.json, note-9103.json, note-9105.json  the seeds, untouched
  audit-9101-header.json                           the header mutation (VAT rate)
  audit-9103-line.json                            the line mutation (price and quantity)
  batch-happy.json                                { from, to, notes: [the three seeds] }
  batch-mutated.json                              { from, to, notes: [the two mutations] }

The mutated notes stay coherent documents on purpose: the domain rejects a note
whose taxable base does not match the sum of its line totals, so a mutation of
a line forces the mutation of the totals too. The audit then confronts a
perfectly valid Datom document against the one stored in the external ERP.
"""

import json
import sys
from decimal import Decimal, ROUND_HALF_UP
from pathlib import Path

PAYLOAD_DIR = Path(__file__).resolve().parent / "payloads"

RATE = Decimal("20.00")
MUTATED_LINE_NUMBER = 3
MUTATED_UNIT_PRICE = Decimal("70.00")
MUTATED_QUANTITY = Decimal("2.000")
# The REST contract of the bridge carries every date in the canonical format of the
# Spanish market, dd-MM-yyyy (ADR-061), and the range of the batch is a LocalDate
# like any other date of the contract.
FROM_DATE = "01-11-2026"
TO_DATE = "30-11-2026"


def load(name):
    return json.loads((PAYLOAD_DIR / name).read_text(encoding="utf-8"))


def dump(out_dir, name, payload):
    (out_dir / name).write_text(
        json.dumps(payload, indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
    )


def decimal(value):
    return Decimal(str(value))


def line_total(line):
    pricing = line["pricing"]
    amount = decimal(pricing["unitPrice"]) * decimal(line["quantity"])
    discount = pricing.get("discount") or {}
    kind = discount.get("kind", "NONE")
    if kind == "FIXED_AMOUNT":
        amount -= decimal(discount.get("amount", 0))
    elif kind == "PERCENTAGE_CASCADE":
        for step in discount.get("percentageSteps", []):
            amount = amount * (Decimal(100) - decimal(step)) / Decimal(100)
    return amount


def vat_rate(note):
    return decimal(note["taxConfiguration"]["vatRates"][0]["rate"])


def retotal(note, rate):
    base = sum((line_total(line) for line in note["lines"]), Decimal("0"))
    tax = (base * rate / Decimal(100)).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    withholding = decimal(note["totals"]["withholdingAmount"])
    total = base + tax - withholding
    note["totals"]["taxableBase"] = float(base)
    note["totals"]["taxAmount"] = float(tax)
    note["totals"]["total"] = float(total)
    breakdown = note["totals"]["breakdown"][0]
    breakdown["percentage"] = float(rate)
    breakdown["taxableBase"] = float(base)
    breakdown["taxAmount"] = float(tax)
    breakdown["totalAmount"] = float(total)


def header_mutation(seed):
    """The header of the note says a 20% VAT: the total of the header differs."""
    note = json.loads(json.dumps(seed))
    note["taxConfiguration"]["vatRates"][0]["rate"] = float(RATE)
    for line in note["lines"]:
        line["taxInfo"]["vatRate"] = float(RATE)
    retotal(note, RATE)
    return note


def line_mutation(seed):
    """The line 3 of the note says another price and another quantity."""
    note = json.loads(json.dumps(seed))
    line = next(
        line
        for line in note["lines"]
        if line["hierarchy"]["lineNumber"] == MUTATED_LINE_NUMBER
    )
    line["pricing"]["unitPrice"] = float(MUTATED_UNIT_PRICE)
    line["quantity"] = float(MUTATED_QUANTITY)
    retotal(note, vat_rate(note))
    return note


def main():
    out_dir = Path(sys.argv[1]) if len(sys.argv) > 1 else PAYLOAD_DIR.parent / "generated"
    out_dir.mkdir(parents=True, exist_ok=True)

    seed_9101 = load("note-9101.json")
    seed_9103 = load("note-9103.json")
    seed_9105 = load("note-9105.json")

    mutated_9101 = header_mutation(seed_9101)
    mutated_9103 = line_mutation(seed_9103)

    dump(out_dir, "note-9101.json", seed_9101)
    dump(out_dir, "note-9103.json", seed_9103)
    dump(out_dir, "note-9105.json", seed_9105)
    dump(out_dir, "audit-9101-header.json", mutated_9101)
    dump(out_dir, "audit-9103-line.json", mutated_9103)
    dump(
        out_dir,
        "batch-happy.json",
        {"from": FROM_DATE, "to": TO_DATE, "notes": [seed_9101, seed_9103, seed_9105]},
    )
    dump(
        out_dir,
        "batch-mutated.json",
        {"from": FROM_DATE, "to": TO_DATE, "notes": [mutated_9101, mutated_9103]},
    )

    print(f"payloads written to {out_dir}")


if __name__ == "__main__":
    main()
