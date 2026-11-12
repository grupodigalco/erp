#!/usr/bin/env python3
"""Builds the audit payloads of the RF-8d consistency audit.

It reads the canonical purchase note payloads (copied verbatim from
docs/design/purchases/purchase-note-postman-payloads.md) and writes, in the
output directory:

  note-42.json, note-43.json, note-44.json          the seeds, untouched
  audit-42-header.json                              the header mutation (total amount)
  audit-43-line.json                                the line mutation (price and quantity)
  audit-missing.json                                a note that was never synchronized
  batch-happy.json                                  { startDate, endDate, notes: [the three seeds] }
  batch-mutated.json                                { startDate, endDate, notes: [the two mutations] }

The mutated notes stay coherent documents on purpose: the domain rejects a note
whose taxable base does not match the sum of its line subtotals, so a mutation of
a line forces the mutation of the base too. The audit then confronts a perfectly
valid Datom document against the one stored in the external ERP.

The range of the batch is written in the canonical format of the Spanish market,
dd-MM-yyyy (ADR-061): the whole REST edge of the bridge carries one single date
convention.
"""

import json
import sys
from decimal import Decimal, ROUND_HALF_UP
from pathlib import Path

PAYLOAD_DIR = Path(__file__).resolve().parent / "payloads"

MUTATED_LINE_NUMBER = 2
MUTATED_UNIT_PRICE = Decimal("30.00")
MUTATED_QUANTITY = Decimal("4.000000")
MUTATED_TOTAL = Decimal("130.00")
MISSING_NOTE_NUMBER = 9999
# The REST contract of the bridge carries every date in the canonical format of the
# Spanish market, dd-MM-yyyy (ADR-061), and the window of the batch is a LocalDate
# like any other date of the contract.
START_DATE = "01-03-2026"
END_DATE = "31-03-2026"


def load(name):
    return json.loads((PAYLOAD_DIR / name).read_text(encoding="utf-8"))


def dump(out_dir, name, payload):
    (out_dir / name).write_text(
        json.dumps(payload, indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
    )


def decimal(value):
    return Decimal(str(value))


def line_subtotal(line):
    return decimal(line["subtotal"])


def retotal(note):
    """The taxable base is the sum of the subtotals of the lines: the document stays coherent."""
    base = sum((line_subtotal(line) for line in note["lines"]), Decimal("0"))
    tax = (base * Decimal("21") / Decimal(100)).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    total = base + tax
    note["taxableBase"] = float(base)
    note["vatAmount"] = float(tax)
    note["totalAmount"] = float(total)


def header_mutation(seed):
    """The header of the note declares another total: the total of the header differs."""
    note = json.loads(json.dumps(seed))
    note["totalAmount"] = float(MUTATED_TOTAL)
    return note


def line_mutation(seed):
    """The line 2 of the note says another price and another quantity."""
    note = json.loads(json.dumps(seed))
    line = next(
        line
        for line in note["lines"]
        if line["lineNumber"] == MUTATED_LINE_NUMBER
    )
    line["quantity"] = float(MUTATED_QUANTITY)
    line["unitPrice"] = float(MUTATED_UNIT_PRICE)
    line["subtotal"] = float(MUTATED_QUANTITY * MUTATED_UNIT_PRICE)
    retotal(note)
    return note


def missing_note(seed):
    """A note that was never synchronized: the report is NOTE_MISSING_IN_ERP."""
    note = json.loads(json.dumps(seed))
    note["number"] = MISSING_NOTE_NUMBER
    return note


def main():
    out_dir = Path(sys.argv[1]) if len(sys.argv) > 1 else PAYLOAD_DIR.parent / "generated"
    out_dir.mkdir(parents=True, exist_ok=True)

    seed_42 = load("note-42.json")
    seed_43 = load("note-43.json")
    seed_44 = load("note-44.json")

    mutated_42 = header_mutation(seed_42)
    mutated_43 = line_mutation(seed_43)

    dump(out_dir, "note-42.json", seed_42)
    dump(out_dir, "note-43.json", seed_43)
    dump(out_dir, "note-44.json", seed_44)
    dump(out_dir, "audit-42-header.json", mutated_42)
    dump(out_dir, "audit-43-line.json", mutated_43)
    dump(out_dir, "audit-missing.json", missing_note(seed_44))
    dump(
        out_dir,
        "batch-happy.json",
        {
            "startDate": START_DATE,
            "endDate": END_DATE,
            "notes": [seed_42, seed_43, seed_44],
        },
    )
    dump(
        out_dir,
        "batch-mutated.json",
        {
            "startDate": START_DATE,
            "endDate": END_DATE,
            "notes": [mutated_42, mutated_43],
        },
    )

    print(f"payloads written to {out_dir}")


if __name__ == "__main__":
    main()
