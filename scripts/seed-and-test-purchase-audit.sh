#!/usr/bin/env bash
#
# Seeds the purchase notes of the RF-8d consistency audit and runs the audit checks.
#
# The script is READ ONLY with respect to the audit endpoints and NEVER deletes
# anything: the purchase notes it synchronizes stay in the database of the running
# application, so the manual testing from Postman can continue on top of them.
#
# What it does:
#   1. seeds three purchase notes through POST /api/purchase-notes/sync
#   2. audits one note (identical) through POST /api/purchase-notes/audit
#   3. audits the note with a mutated header and the note with a mutated line
#   4. audits a note that was never synchronized (NOTE_MISSING_IN_ERP)
#   5. audits the three notes through POST /api/purchase-notes/audit/batch (happy path)
#   6. audits the batch with the mutations and one note omitted (NOTE_UNEXPECTED_IN_ERP)
#
# Usage:
#   scripts/seed-and-test-purchase-audit.sh
#   BASE_URL=http://localhost:8086 ERP_TOKEN=my-token scripts/seed-and-test-purchase-audit.sh
#
# The bridge must be running with the `test` profile, which is the one that brings
# the H2 in-memory database with the seed, the port 8086 and the bearer token:
#   ./mvnw -pl app spring-boot:run -Dspring-boot.run.profiles=test
#
# Environment:
#   BASE_URL  base URL of the bridge. When it is not set the script probes
#             http://localhost:8086 (the port of the `test` profile) and then
#             http://localhost:8085 and http://localhost:8080, and falls back to
#             http://localhost:8086.
#   ERP_TOKEN bearer token of the API (erp.security.token of the `test` profile
#             is `local-dev-token-change-me`).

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
else
  fail "la auditoría unitaria devolvió ${status}"
  cat "${GENERATED_DIR}/audit-42-ok.json"
  printf '\n'
fi

# 3. Unitary audit of the note with a mutated header: the total of the header differs.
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
