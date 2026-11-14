#!/usr/bin/env bash
#
# Seeds the purchase notes of the RF-8d consistency audit and runs the audit checks.
#
# The script is READ ONLY with respect to the audit endpoints and NEVER deletes
# anything: the purchase notes it synchronizes stay in the database of the running
# application, so the manual testing from Postman can continue on top of them.
#
# The documents travel the rich HTTP contract of ADR-063: a purchase note carries
# its series, its dates, its references, its provider, its payment method, its
# fiscal configuration, its totals with the VAT breakdown, its shipping details,
# its currency and its lines with the pricing, the discount and the tax of every
# line. The response of the synchronization is the rehydrated purchase note
# (PurchaseNoteDto), and the script checks that shape before auditing.
#
# What it does:
#   1. seeds three purchase notes through POST /api/purchase-notes/sync and
#      validates the rehydrated answer (the shape of the PurchaseNoteDto)
#   2. audits one note (identical) through POST /api/purchase-notes/audit
#   3. audits the note with a mutated header (VAT rate) and the note with a
#      mutated line (price and quantity)
#   4. audits a note that was never synchronized (NOTE_MISSING_IN_ERP)
#   5. audits the three notes through POST /api/purchase-notes/audit/batch (happy path)
#   6. audits the batch with the mutations and one note omitted (NOTE_UNEXPECTED_IN_ERP)
#
# Usage:
#   scripts/seed-and-test-purchase-audit.sh
#   BASE_URL=http://localhost:8086 ERP_TOKEN=my-token scripts/seed-and-test-purchase-audit.sh
#
# The bridge must be running against a Wingest-like database with the seed of
# the catalogue (provider 3366, the articles of the notes and the payment method XI).
# The deployed environment is the Docker stack of the `dev` profile, which publishes
# the bridge on 8085 and SQL Server on 1433:
#   docker compose up -d --build
#
# Environment:
#   BASE_URL  base URL of the bridge. When it is not set the script probes
#             http://localhost:8086 (the port of the `test` profile) and then
#             http://localhost:8085 and http://localhost:8080, and falls back to
#             http://localhost:8086.
#   ERP_TOKEN bearer token of the API (erp.security.token of the `test` and `dev`
#             profiles is `local-dev-token-change-me`).

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SUPPORT_DIR="${SCRIPT_DIR}/purchase-audit"
PAYLOAD_DIR="${SUPPORT_DIR}/payloads"
GENERATED_DIR="$(mktemp -d "${TMPDIR:-/tmp}/erp-purchase-audit.XXXXXX")"
trap 'rm -rf "${GENERATED_DIR}"' EXIT

TOKEN="${ERP_TOKEN:-local-dev-token-change-me}"

if [ -t 1 ]; then
  BOLD="$(printf '\033[1m')"
  GREEN="$(printf '\033[32m')"
  RED="$(printf '\033[31m')"
  YELLOW="$(printf '\033[33m')"
  RESET="$(printf '\033[0m')"
else
  BOLD=""; GREEN=""; RED=""; YELLOW=""; RESET=""
fi

FAILURES=0

section() {
  printf '\n%s==> %s%s\n' "${BOLD}" "$1" "${RESET}"
}

info() {
  printf '    %s\n' "$1"
}

ok() {
  printf '    %sOK%s   %s\n' "${GREEN}" "${RESET}" "$1"
}

warn() {
  printf '    %sWARN%s %s\n' "${YELLOW}" "${RESET}" "$1"
}

fail() {
  printf '    %sFAIL%s %s\n' "${RED}" "${RESET}" "$1"
  FAILURES=$((FAILURES + 1))
}

# ---------------------------------------------------------------- base url ---

resolve_base_url() {
  if [ -n "${BASE_URL:-}" ]; then
    printf '%s' "${BASE_URL}"
    return
  fi
  for candidate in http://localhost:8086 http://localhost:8085 http://localhost:8080; do
    if curl -fsS -m 3 "${candidate}/actuator/health" > /dev/null 2>&1; then
      printf '%s' "${candidate}"
      return
    fi
  done
  printf '%s' "http://localhost:8086"
}

BASE_URL_RESOLVED="$(resolve_base_url)"
BASE_URL="${BASE_URL_RESOLVED%/}"

# ------------------------------------------------------------------- calls ---

# post <path> <payload file> <response file>: prints the HTTP status code.
post() {
  local path="$1"
  local payload="$2"
  local response="$3"
  curl -sS -o "${response}" -w '%{http_code}' \
    -X POST "${BASE_URL}${path}" \
    -H 'Content-Type: application/json' \
    -H "Authorization: Bearer ${TOKEN}" \
    --data-binary "@${payload}"
}

# report <response file>: prints the human readable report of an audit response.
report() {
  python3 "${SUPPORT_DIR}/render-report.py" "$1"
}

# counts <response file>: prints the machine readable counts of an audit response.
counts() {
  python3 "${SUPPORT_DIR}/render-report.py" "$1" --counts
}

# rehydrated <payload file> <response file>: prints the deviations of the
# rehydrated purchase note against the document that Datom sent. The comparison
# only covers the values that the external ERP really persists: the exercise
# travels with two digits (ADR-037), the header has no delivery date, no
# periodicity and no trade name of the provider, and the line has no warranty.
# The amounts are compared with a tolerance of half a cent.
rehydrated() {
  python3 - "${1}" "${2}" <<'PY'
import json
import sys

with open(sys.argv[1], encoding="utf-8") as handle:
    sent = json.load(handle)
with open(sys.argv[2], encoding="utf-8") as handle:
    got = json.load(handle)

TOLERANCE = 0.005
problems = []


def number(value):
    return None if value is None else float(value)


def same_number(label, expected, actual):
    if expected is None:
        return
    if actual is None:
        problems.append(f"{label} ausente")
        return
    if abs(float(expected) - float(actual)) > TOLERANCE:
        problems.append(f"{label} {actual} != {expected}")


def same_text(label, expected, actual):
    if expected is None:
        return
    if actual != expected:
        problems.append(f"{label} {actual!r} != {expected!r}")


# The exercise is stored with two digits, so the rehydrated note carries 26.
same_number("exercise", sent["exercise"] % 100, got.get("exercise"))
same_text("series", sent["series"], got.get("series"))
same_number("number", sent["number"], got.get("number"))

dates = got.get("dates") or {}
sent_dates = sent.get("dates") or {}
same_text("dates.issueDate", sent_dates.get("issueDate"), dates.get("issueDate"))
same_text("dates.orderDate", sent_dates.get("orderDate"), dates.get("orderDate"))

provider = got.get("provider") or {}
same_number("provider.code", (sent.get("provider") or {}).get("code"), provider.get("code"))

payment = got.get("paymentMethod") or {}
same_text("paymentMethod.paymentMethod",
          (sent.get("paymentMethod") or {}).get("paymentMethod"),
          payment.get("paymentMethod"))
if "numberOfPayments" not in payment:
    problems.append("paymentMethod.numberOfPayments ausente")

currency = got.get("currency") or {}
same_text("currency.currency", (sent.get("currency") or {}).get("currency"), currency.get("currency"))

sent_tax = sent.get("taxConfiguration") or {}
tax = got.get("taxConfiguration") or {}
same_text("taxConfiguration.vatRegime", sent_tax.get("vatRegime"), tax.get("vatRegime"))
same_text("taxConfiguration.vatExemption", sent_tax.get("vatExemption"), tax.get("vatExemption"))
sent_rates = {rate["vatType"]: rate["percentage"] for rate in sent_tax.get("vatRates") or []}
got_rates = {rate["vatType"]: rate["percentage"] for rate in tax.get("vatRates") or []}
for vat_type, percentage in sent_rates.items():
    if vat_type not in got_rates:
        problems.append(f"taxConfiguration.vatRates sin {vat_type}")
        continue
    same_number(f"taxConfiguration.vatRates[{vat_type}].percentage", percentage, got_rates[vat_type])

sent_totals = sent.get("totals") or {}
totals = got.get("totals") or {}
for field in ("taxableBase", "taxAmount", "withholdingAmount", "total"):
    same_number(f"totals.{field}", sent_totals.get(field), totals.get(field))

sent_breakdown = sent_totals.get("breakdown") or []
got_breakdown = totals.get("breakdown") or []
if len(sent_breakdown) != len(got_breakdown):
    problems.append(f"totals.breakdown con {len(got_breakdown)} lineas, se esperaban {len(sent_breakdown)}")
else:
    for index, (expected_line, actual_line) in enumerate(zip(sent_breakdown, got_breakdown)):
        same_text(f"totals.breakdown[{index}].vatType",
                  expected_line["vatType"], actual_line.get("vatType"))
        for field in ("percentage", "taxableBase", "taxAmount", "totalAmount"):
            same_number(f"totals.breakdown[{index}].{field}",
                        expected_line.get(field), actual_line.get(field))

sent_lines = sent.get("lines") or []
got_lines = got.get("lines") or []
if len(sent_lines) != len(got_lines):
    problems.append(f"{len(got_lines)} lineas, se esperaban {len(sent_lines)}")
else:
    for index, (expected_line, actual_line) in enumerate(zip(sent_lines, got_lines)):
        same_number(f"lines[{index}].lineNumber",
                    expected_line["lineNumber"], actual_line.get("lineNumber"))
        same_text(f"lines[{index}].sku", expected_line["sku"], actual_line.get("sku"))
        same_number(f"lines[{index}].quantity",
                    expected_line["quantity"], actual_line.get("quantity"))
        expected_pricing = expected_line.get("pricing") or {}
        actual_pricing = actual_line.get("pricing") or {}
        for field in ("unitCost", "unitPrice"):
            same_number(f"lines[{index}].pricing.{field}",
                        expected_pricing.get(field), actual_pricing.get(field))
        expected_tax = expected_line.get("taxInfo") or {}
        actual_tax = actual_line.get("taxInfo") or {}
        same_text(f"lines[{index}].taxInfo.vatType",
                  expected_tax.get("vatType"), actual_tax.get("vatType"))
        same_number(f"lines[{index}].taxInfo.vatRate",
                    expected_tax.get("vatRate"), actual_tax.get("vatRate"))
        if set(expected_line.get("serialNumbers") or []) != set(actual_line.get("serialNumbers") or []):
            problems.append(f"lines[{index}].serialNumbers no coinciden")

print("; ".join(problems))
PY
}

# shape <response file>: prints the properties of the PurchaseNoteDto that the
# rehydrated answer of the synchronization must carry.
shape() {
  python3 - "${1}" <<'PY'
import json
import sys

with open(sys.argv[1], encoding="utf-8") as handle:
    note = json.load(handle)

NOTE_KEYS = [
    "exercise", "series", "number", "dates", "references", "provider", "commercialAgent",
    "paymentMethod", "billingType", "taxConfiguration", "totals", "shippingDetails",
    "observations", "currency", "lines",
]
PAYMENT_KEYS = ["paymentMethod", "paymentDays", "intervalDays", "numberOfPayments"]
TOTALS_KEYS = ["taxableBase", "taxAmount", "withholdingAmount", "total", "breakdown"]
LINE_KEYS = [
    "lineNumber", "sku", "description", "weight", "quantity", "warrantyDays",
    "pricing", "taxInfo", "serialNumbers", "batches",
]
PRICING_KEYS = ["unitCost", "unitPrice", "discount"]
TAX_INFO_KEYS = ["vatType", "vatRate"]

problems = []


def require(container, keys, where):
    if container is None:
        problems.append(f"{where} ausente")
        return
    for key in keys:
        if key not in container:
            problems.append(f"{where} sin '{key}'")


require(note, NOTE_KEYS, "la nota")
require(note.get("paymentMethod"), PAYMENT_KEYS, "paymentMethod")
require(note.get("totals"), TOTALS_KEYS, "totals")
for index, line in enumerate(note.get("lines") or []):
    require(line, LINE_KEYS, f"lines[{index}]")
    require(line.get("pricing"), PRICING_KEYS, f"lines[{index}].pricing")
    require(line.get("taxInfo"), TAX_INFO_KEYS, f"lines[{index}].taxInfo")

print("; ".join(problems))
PY
}

# contract <response file> <unit|batch>: prints the deviations of the response from
# the canonical audit contract of the bridge (shared/application/audit/http/): the
# properties of the contract that are missing, the obsolete ones and the physical
# columns of the external ERP that must never travel in the report.
contract() {
  python3 - "${1}" "${2}" <<'PY'
import json
import sys

path, kind = sys.argv[1], sys.argv[2]
with open(path, encoding="utf-8") as handle:
    report = json.load(handle)

DISCREPANCY_KEYS = {
    "documentKey", "scope", "lineNumber", "code", "field", "expectedValue", "actualValue", "severity",
}
FINDING_KEYS = {"type", "documentKey", "severity"}
RAW_COLUMNS = {"CAN", "EJEALB", "NUMALB", "FECALB", "CODPRO", "TOTFAC"}

problems = []

if kind == "batch":
    for key in ("from", "to", "results", "unexpectedInErp"):
        if key not in report:
            problems.append(f"falta '{key}'")
    for key in ("startDate", "endDate", "reports"):
        if key in report:
            problems.append(f"propiedad obsoleta '{key}'")
    results = report.get("results") or []
else:
    for key in ("documentKey", "discrepancies"):
        if key not in report:
            problems.append(f"falta '{key}'")
    results = [report]

for result in results:
    for discrepancy in result.get("discrepancies") or []:
        for key in ("documentKey", "scope", "code", "severity"):
            if key not in discrepancy:
                problems.append(f"la discrepancia no lleva '{key}'")
        for key in discrepancy:
            if key not in DISCREPANCY_KEYS:
                problems.append(f"la discrepancia lleva '{key}'")

for finding in report.get("unexpectedInErp") or []:
    for key in ("type", "documentKey", "severity"):
        if key not in finding:
            problems.append(f"el hallazgo no lleva '{key}'")
    for key in finding:
        if key not in FINDING_KEYS:
            problems.append(f"el hallazgo lleva '{key}'")
    for key in RAW_COLUMNS & set(finding):
        problems.append(f"el hallazgo expone la columna fisica '{key}'")

print("; ".join(problems))
PY
}

# severities <response file>: prints the severities of the findings of unexpectedInErp.
severities() {
  python3 - "${1}" <<'PY'
import json
import sys

with open(sys.argv[1], encoding="utf-8") as handle:
    report = json.load(handle)
print(",".join(finding.get("severity", "-") for finding in report.get("unexpectedInErp") or []))
PY
}

# -------------------------------------------------------------------- main ---

section "Entorno"
info "base url ....... ${BASE_URL}"
info "token .......... ${TOKEN:0:6}…"
info "payloads ...... ${PAYLOAD_DIR}"
info "generados ..... ${GENERATED_DIR}"

if ! curl -fsS -m 5 "${BASE_URL}/actuator/health" > /dev/null 2>&1; then
  fail "the bridge is not answering on ${BASE_URL}/actuator/health"
  info "start it with: ./mvnw -pl app spring-boot:run -Dspring-boot.run.profiles=test"
  exit 1
fi
ok "the bridge is up"

python3 "${SUPPORT_DIR}/build-payloads.py" "${GENERATED_DIR}" > /dev/null
ok "audit payloads built"

# 1. Seed: the three purchase notes of the catalog, synchronized through the API.
section "1 · Siembra de los albaranes (POST /api/purchase-notes/sync)"
for note in 42 43 44; do
  status="$(post '/api/purchase-notes/sync' "${GENERATED_DIR}/note-${note}.json" "${GENERATED_DIR}/sync-${note}.json")"
  if [ "${status}" = "200" ]; then
    ok "albarán ${note} sincronizado (200)"
    problems="$(rehydrated "${GENERATED_DIR}/note-${note}.json" "${GENERATED_DIR}/sync-${note}.json")"
    if [ -z "${problems}" ]; then
      ok "el albarán ${note} rehidratado conserva el contrato enviado"
    else
      fail "el albarán ${note} rehidratado no coincide con lo enviado: ${problems}"
    fi
    problems="$(shape "${GENERATED_DIR}/sync-${note}.json")"
    if [ -z "${problems}" ]; then
      ok "la respuesta del albarán ${note} tiene la forma del PurchaseNoteDto"
    else
      fail "la respuesta del albarán ${note} no tiene la forma del PurchaseNoteDto: ${problems}"
    fi
  else
    fail "albarán ${note} sincronizado con status ${status}"
    cat "${GENERATED_DIR}/sync-${note}.json"
    printf '\n'
  fi
done

# 2. Unitary audit of an identical note: the report must be empty.
section "2 · Auditoría unitaria idéntica (POST /api/purchase-notes/audit)"
status="$(post '/api/purchase-notes/audit' "${GENERATED_DIR}/note-42.json" "${GENERATED_DIR}/audit-42-ok.json")"
if [ "${status}" = "200" ]; then
  report "${GENERATED_DIR}/audit-42-ok.json"
  summary="$(counts "${GENERATED_DIR}/audit-42-ok.json")"
  case "${summary}" in
    total=0*) ok "sin discrepancias (${summary})" ;;
    *) fail "se esperaban 0 discrepancias (${summary})" ;;
  esac
  problems="$(contract "${GENERATED_DIR}/audit-42-ok.json" unit)"
  if [ -z "${problems}" ]; then
    ok "la respuesta unitaria usa el contrato canonico de auditoria"
  else
    fail "la respuesta unitaria se aparta del contrato canonico: ${problems}"
  fi
else
  fail "la auditoría unitaria devolvió ${status}"
  cat "${GENERATED_DIR}/audit-42-ok.json"
  printf '\n'
fi

# 3. Unitary audit of the note with a mutated header: the VAT rate of the header differs.
section "3 · Auditoría unitaria con cabecera discrepante (POST /api/purchase-notes/audit)"
status="$(post '/api/purchase-notes/audit' "${GENERATED_DIR}/audit-42-header.json" "${GENERATED_DIR}/audit-42-header-response.json")"
if [ "${status}" = "200" ]; then
  report "${GENERATED_DIR}/audit-42-header-response.json"
  summary="$(counts "${GENERATED_DIR}/audit-42-header-response.json")"
  case "${summary}" in
    *HEADER_FIELD_MISMATCH*) ok "la cabecera se ha detectado como discrepante (${summary})" ;;
    *) fail "se esperaba una HEADER_FIELD_MISMATCH (${summary})" ;;
  esac
else
  fail "la auditoría unitaria devolvió ${status}"
  cat "${GENERATED_DIR}/audit-42-header-response.json"
  printf '\n'
fi

# 4. Unitary audit of the note with a mutated line: the price and the quantity differ.
section "4 · Auditoría unitaria con línea discrepante (POST /api/purchase-notes/audit)"
status="$(post '/api/purchase-notes/audit' "${GENERATED_DIR}/audit-43-line.json" "${GENERATED_DIR}/audit-43-line-response.json")"
if [ "${status}" = "200" ]; then
  report "${GENERATED_DIR}/audit-43-line-response.json"
  summary="$(counts "${GENERATED_DIR}/audit-43-line-response.json")"
  case "${summary}" in
    *LINE_FIELD_MISMATCH*) ok "la línea discrepante se ha detectado (${summary})" ;;
    *) fail "se esperaba una LINE_FIELD_MISMATCH (${summary})" ;;
  esac
else
  fail "la auditoría unitaria devolvió ${status}"
  cat "${GENERATED_DIR}/audit-43-line-response.json"
  printf '\n'
fi

# 5. Unitary audit of a note that was never synchronized: NOTE_MISSING_IN_ERP, not an error.
section "5 · Auditoría unitaria de un albarán inexistente (POST /api/purchase-notes/audit)"
status="$(post '/api/purchase-notes/audit' "${GENERATED_DIR}/audit-missing.json" "${GENERATED_DIR}/audit-missing-response.json")"
if [ "${status}" = "200" ]; then
  report "${GENERATED_DIR}/audit-missing-response.json"
  summary="$(counts "${GENERATED_DIR}/audit-missing-response.json")"
  case "${summary}" in
    *NOTE_MISSING_IN_ERP*) ok "el albarán ausente se ha detectado (${summary})" ;;
    *) fail "se esperaba una NOTE_MISSING_IN_ERP (${summary})" ;;
  esac
else
  fail "la auditoría unitaria devolvió ${status}"
  cat "${GENERATED_DIR}/audit-missing-response.json"
  printf '\n'
fi

# 6. Batch audit of the seeded notes: the happy path.
section "6 · Auditoría por lotes, camino feliz (POST /api/purchase-notes/audit/batch)"
status="$(post '/api/purchase-notes/audit/batch' "${GENERATED_DIR}/batch-happy.json" "${GENERATED_DIR}/batch-happy-response.json")"
if [ "${status}" = "200" ]; then
  report "${GENERATED_DIR}/batch-happy-response.json"
  summary="$(counts "${GENERATED_DIR}/batch-happy-response.json")"
  case "${summary}" in
    "total=0 unexpected=0"*) ok "lote consistente (${summary})" ;;
    *) fail "se esperaban 0 discrepancias en el lote (${summary})" ;;
  esac
  problems="$(contract "${GENERATED_DIR}/batch-happy-response.json" batch)"
  if [ -z "${problems}" ]; then
    ok "la respuesta por lotes usa el contrato canonico de auditoria"
  else
    fail "la respuesta por lotes se aparta del contrato canonico: ${problems}"
  fi
else
  fail "la auditoría por lotes devolvió ${status}"
  cat "${GENERATED_DIR}/batch-happy-response.json"
  printf '\n'
fi

# 7. Batch audit of the mutated notes: one note is omitted on purpose.
section "7 · Auditoría por lotes con discrepancias (POST /api/purchase-notes/audit/batch)"
status="$(post '/api/purchase-notes/audit/batch' "${GENERATED_DIR}/batch-mutated.json" "${GENERATED_DIR}/batch-mutated-response.json")"
if [ "${status}" = "200" ]; then
  report "${GENERATED_DIR}/batch-mutated-response.json"
  summary="$(counts "${GENERATED_DIR}/batch-mutated-response.json")"
  case "${summary}" in
    *LINE_FIELD_MISMATCH*) ok "la línea discrepante se ha detectado (${summary})" ;;
    *) fail "se esperaba una LINE_FIELD_MISMATCH (${summary})" ;;
  esac
  case "${summary}" in
    *NOTE_UNEXPECTED_IN_ERP*) ok "el albarán omitido se ha detectado (${summary})" ;;
    *) fail "se esperaba una NOTE_UNEXPECTED_IN_ERP (${summary})" ;;
  esac
  found_severities="$(severities "${GENERATED_DIR}/batch-mutated-response.json")"
  case "${found_severities}" in
    *WARNING*) ok "el hallazgo del albarán omitido es WARNING (${found_severities})" ;;
    *) fail "se esperaba una severidad WARNING en NOTE_UNEXPECTED_IN_ERP (${found_severities})" ;;
  esac
  problems="$(contract "${GENERATED_DIR}/batch-mutated-response.json" batch)"
  if [ -z "${problems}" ]; then
    ok "la respuesta por lotes usa el contrato canonico de auditoria"
  else
    fail "la respuesta por lotes se aparta del contrato canonico: ${problems}"
  fi
else
  fail "la auditoría por lotes devolvió ${status}"
  cat "${GENERATED_DIR}/batch-mutated-response.json"
  printf '\n'
fi

section "Resumen"
if [ "${FAILURES}" -eq 0 ]; then
  printf '    %sTodas las comprobaciones han pasado.%s\n' "${GREEN}" "${RESET}"
else
  printf '    %s%s comprobación(es) fallida(s).%s\n' "${RED}" "${FAILURES}" "${RESET}"
fi
info "los albaranes 42, 43 y 44 siguen en la base de datos: nada se ha borrado"
info "sigue probando desde Postman contra ${BASE_URL}/api/purchase-notes"

exit "${FAILURES}"
