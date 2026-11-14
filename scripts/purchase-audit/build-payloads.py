#!/usr/bin/env python3
"""Construye los payloads de la auditoría de consistencia de albaranes de compra (RF-8d).

Lee las semillas canónicas (scripts/purchase-audit/payloads/note-42.json,
note-43.json y note-44.json, escritas con el contrato HTTP rico de ADR-063) y
escribe, en el directorio de salida:

  note-42.json, note-43.json, note-44.json  las semillas, recalculadas
  audit-42-header.json                      la mutación de cabecera (IVA 21 -> 10)
  audit-43-line.json                        la mutación de línea (precio y cantidad)
  audit-missing.json                        un albarán nunca sincronizado
  batch-happy.json                          { from, to, notes: [las tres semillas] }
  batch-mutated.json                        { from, to, notes: [las dos mutaciones] }

Los totales de cada documento se recalculan siempre a partir de sus líneas, con
la misma aritmética del dominio (LineCommercialPricing y DocumentTotals): el
importe de la línea es el precio por cantidad menos el descuento, y el total del
documento es la base más la cuota menos la retención. Una mutación deja por eso
un documento coherente y válido: si el documento no lo estuviera, el dominio lo
rechazaría con un 422 y la auditoría no llegaría a ejecutarse.

El rango del lote va en el formato canónico del mercado español, dd-MM-yyyy
(ADR-061), como todas las fechas del borde REST del bridge.
"""

import json
import sys
from decimal import Decimal, ROUND_HALF_UP
from pathlib import Path

PAYLOAD_DIR = Path(__file__).resolve().parent / "payloads"

MONEY_SCALE = Decimal("0.01")
HUNDRED = Decimal("100")

# La cabecera mutada baja el IVA del tipo STANDARD del 21% al 10%.
MUTATED_VAT_TYPE = "STANDARD"
MUTATED_VAT_PERCENTAGE = Decimal("10.00")

# La línea mutada cambia el precio y la cantidad de la línea 3 del albarán 43.
MUTATED_LINE_NUMBER = 3
MUTATED_UNIT_PRICE = Decimal("150.00")
MUTATED_QUANTITY = Decimal("2.000")

MISSING_NOTE_NUMBER = 9999
# La ventana del lote es una LocalDate como cualquier otra fecha del contrato.
FROM_DATE = "01-03-2026"
TO_DATE = "31-03-2026"


def load(name):
    return json.loads((PAYLOAD_DIR / name).read_text(encoding="utf-8"))


def dump(out_dir, name, payload):
    (out_dir / name).write_text(
        json.dumps(payload, indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
    )


def copy(out_dir, name):
    """Copia la semilla tal cual, sin reserializarla: la semilla es la fuente canónica."""
    (out_dir / name).write_text((PAYLOAD_DIR / name).read_text(encoding="utf-8"), encoding="utf-8")


def decimal(value):
    return Decimal(str(value))


def money(value):
    """Redondea a la escala del dinero del dominio (dos decimales, HALF_UP)."""
    return decimal(value).quantize(MONEY_SCALE, rounding=ROUND_HALF_UP)


def line_total(line):
    """El importe de la línea: el precio por la cantidad, menos el descuento.

    El descuento en cascada descuenta cada escalón sobre lo que queda del
    importe anterior, y cada escalón se redondea a dos decimales, igual que
    LineDiscount.cascadeAmount.
    """
    pricing = line["pricing"]
    gross = money(decimal(pricing["unitPrice"]) * decimal(line["quantity"]))
    discount = pricing.get("discount") or {}
    kind = discount.get("kind", "NONE")
    if kind == "FIXED_AMOUNT":
        fixed = discount.get("fixedAmount")
        return gross - (money(fixed) if fixed is not None else Decimal("0.00"))
    if kind == "PERCENTAGE_CASCADE":
        remaining = gross
        for step in discount.get("percentageSteps") or []:
            step_discount = money(remaining * decimal(step) / HUNDRED)
            remaining -= step_discount
        return remaining
    return gross


def vat_percentage(note, vat_type):
    """El porcentaje del tipo impositivo tal y como lo declara la cabecera."""
    for rate in note["taxConfiguration"].get("vatRates") or []:
        if rate["vatType"] == vat_type:
            return decimal(rate["percentage"])
    return Decimal("0")


def withholding_amount(note):
    """La retención del documento: el importe retenido sobre su base."""
    withholding = note["taxConfiguration"].get("withholding")
    if not withholding:
        return Decimal("0.00")
    base = withholding.get("base")
    rate = withholding.get("rate")
    if base is None or rate is None:
        return money(withholding.get("amount") or 0)
    return money(decimal(base) * decimal(rate) / HUNDRED)


def retotal(note):
    """Recalcula base, cuota, retención, total y desglose de un albarán.

    El desglose agrupa las líneas por tipo impositivo: la base de cada tipo es
    la suma de los importes de sus líneas, que es exactamente la regla de
    coherencia del agregado (PurchaseNote.requireTotalsCoherence).
    """
    bases = {}
    for line in note["lines"]:
        vat_type = line["taxInfo"]["vatType"]
        bases[vat_type] = bases.get(vat_type, Decimal("0")) + line_total(line)

    breakdown = []
    taxable_base = Decimal("0")
    tax_amount = Decimal("0")
    for vat_type, base in bases.items():
        percentage = vat_percentage(note, vat_type)
        tax = money(base * percentage / HUNDRED)
        taxable_base += base
        tax_amount += tax
        breakdown.append(
            {
                "vatType": vat_type,
                "percentage": float(percentage),
                "taxableBase": float(base),
                "taxAmount": float(tax),
                "totalAmount": float(base + tax),
            }
        )

    withholding = withholding_amount(note)
    note["taxConfiguration"]["withholding"] = (
        {
            "rate": note["taxConfiguration"]["withholding"]["rate"],
            "base": note["taxConfiguration"]["withholding"]["base"],
            "amount": float(withholding),
        }
        if note["taxConfiguration"].get("withholding")
        else None
    )
    # La línea no guarda su propio tipo impositivo en el ERP: el tipo vive en la
    # cabecera, así que el porcentaje de la línea es el de su tipo.
    for line in note["lines"]:
        line["taxInfo"]["vatRate"] = float(vat_percentage(note, line["taxInfo"]["vatType"]))

    note["totals"]["taxableBase"] = float(taxable_base)
    note["totals"]["taxAmount"] = float(tax_amount)
    note["totals"]["withholdingAmount"] = float(withholding)
    note["totals"]["total"] = float(taxable_base + tax_amount - withholding)
    note["totals"]["breakdown"] = breakdown
    return note


def header_mutation(seed):
    """La cabecera del albarán declara otro tipo impositivo: el 10% en vez del 21%."""
    note = json.loads(json.dumps(seed))
    for rate in note["taxConfiguration"]["vatRates"]:
        if rate["vatType"] == MUTATED_VAT_TYPE:
            rate["percentage"] = float(MUTATED_VAT_PERCENTAGE)
    return retotal(note)


def line_mutation(seed):
    """La línea 3 del albarán declara otro precio y otra cantidad."""
    note = json.loads(json.dumps(seed))
    line = next(
        line for line in note["lines"] if line["lineNumber"] == MUTATED_LINE_NUMBER
    )
    line["pricing"]["unitPrice"] = float(MUTATED_UNIT_PRICE)
    line["quantity"] = float(MUTATED_QUANTITY)
    return retotal(note)


def missing_note(seed):
    """Un albarán que nunca se sincronizó: el informe es NOTE_MISSING_IN_ERP."""
    note = json.loads(json.dumps(seed))
    note["number"] = MISSING_NOTE_NUMBER
    return retotal(note)


def coherent(seed, name):
    """Comprueba que los totales declarados son los que salen de las líneas.

    La semilla es la fuente canónica y se copia tal cual, pero si sus totales
    no son los que la aritmética del dominio calcula, el documento no es válido
    y el generador falla en vez de mandar al ERP un albarán incoherente.
    """
    declared = json.loads(json.dumps(seed))
    recalculated = retotal(json.loads(json.dumps(seed)))
    problems = []
    for field in ("taxableBase", "taxAmount", "withholdingAmount", "total"):
        if money(declared["totals"][field]) != money(recalculated["totals"][field]):
            problems.append(
                f"totals.{field} {recalculated['totals'][field]} != {declared['totals'][field]}"
            )
    declared_breakdown = declared["totals"].get("breakdown") or []
    recalculated_breakdown = recalculated["totals"].get("breakdown") or []
    if len(declared_breakdown) != len(recalculated_breakdown):
        problems.append("totals.breakdown con otro numero de lineas")
    else:
        for index, (expected, actual) in enumerate(zip(declared_breakdown, recalculated_breakdown)):
            for field in ("percentage", "taxableBase", "taxAmount", "totalAmount"):
                if money(expected.get(field)) != money(actual.get(field)):
                    problems.append(
                        f"totals.breakdown[{index}].{field} {actual[field]} != {expected[field]}"
                    )
    if problems:
        raise SystemExit(f"la semilla {name} no es coherente: " + "; ".join(problems))
    return declared


def main():
    out_dir = Path(sys.argv[1]) if len(sys.argv) > 1 else PAYLOAD_DIR.parent / "generated"
    out_dir.mkdir(parents=True, exist_ok=True)

    seed_42 = coherent(load("note-42.json"), "note-42.json")
    seed_43 = coherent(load("note-43.json"), "note-43.json")
    seed_44 = coherent(load("note-44.json"), "note-44.json")

    mutated_42 = header_mutation(seed_42)
    mutated_43 = line_mutation(seed_43)

    copy(out_dir, "note-42.json")
    copy(out_dir, "note-43.json")
    copy(out_dir, "note-44.json")
    dump(out_dir, "audit-42-header.json", mutated_42)
    dump(out_dir, "audit-43-line.json", mutated_43)
    dump(out_dir, "audit-missing.json", missing_note(seed_44))
    dump(
        out_dir,
        "batch-happy.json",
        {
            "from": FROM_DATE,
            "to": TO_DATE,
            "notes": [seed_42, seed_43, seed_44],
        },
    )
    dump(
        out_dir,
        "batch-mutated.json",
        {
            "from": FROM_DATE,
            "to": TO_DATE,
            "notes": [mutated_42, mutated_43],
        },
    )

    print(f"payloads escritos en {out_dir}")


if __name__ == "__main__":
    main()
