---
id: agents-md-skill-extraction
module: docs
title: "Extraer el contenido operativo duplicado de AGENTS.md a skills"
status: closed
updated: 2026-10-03
rf: none
---

# Feature: agents-md-skill-extraction

## Goal

Reducir el contexto fijo enviado en cada petición extrayendo el contenido
operativo duplicado de `AGENTS.md` a 5 skills activables por trigger.
AGENTS.md pasa de índice-denso a router-ligero.

## Why

`AGENTS.md` carga **398 líneas en cada prompt** sin posibilidad de
progressive disclosure. Las Skills (`skills/<name>/SKILL.md`) solo
cargan el frontmatter (nombre + triggers, ~200 tokens) hasta que el
agente las activa por coincidencia de trigger.

Hay tres clases de duplicación que pagamos:

1. **AGENTS.md §4 (Swagger)** y **§5 (TDD)** son duplicados de skills
   listadas como `*(future)*` en AGENTS.md §8.1 — el contenido ya
   existe, solo falta moverlo.
3. **3 ADRs operativos** (naming de gateways ADR-008, truncation
   round-trip/derived ADR-009, two-path VO construction ADR-007 +
   ADR-011) resumen en AGENTS.md §7 pero el agente redispara el ADR
   completo cada vez que toca un mapper / gateway / VO.

## Scope

5 skills nuevas, todas siguiendo el patrón de `skills/clean-architecture/SKILL.md` (formato del proyecto, NO el formato moderno de `skill-creator`):

| Skill | Source | Operacionaliza |
|---|---|---|
| `swagger-contracts` | AGENTS.md §4 (extracción) | Anotaciones Swagger obligatorias |
| `tdd-strict` | AGENTS.md §5 (extracción) | Ciclo rojo→verde→refactor |
| `erp-gateway-naming` | ADR-008 (resumen operativo) | `Erp<X>Gateway` / `<Vendor><X>Gateway` |
| `truncation-policy` | ADR-009 (resumen operativo) | Round-trip vs derived, error 422, dónde vive el check |
| `vo-construction` | ADR-007 + ADR-011 (resumen operativo) | Two-path canonicals, country/phone split |

**Out of scope** (sigue pendiente para un cambio posterior):

- Adelgazar AGENTS.md para que apunte a las 5 skills (cambio 2).
- Skill-registry refresh + `.atl/skill-registry.md` (cambio 3).
- Re-`sdd-verify` las skills vía spec de `skill_clean_architecture` (cambio 4).

## Constraints (operativo)

- **Formato exacto**: frontmatter con `description: >` (folded scalar)
  multi-línea para triggers; secciones `## Core Principle`, `## Scoring`
  (tabla 0/1/2 con pass band + cómo verificar), secciones numeradas
  `### 1. ...` con `Core concept` + `Why it works` + `Example` o
  anti-pattern, `## Project Anchors` (sin número, defer a AGENTS.md §X
  y `docs/architecture/adr/ADR-XXX`).
- **Subcarpetas obligatorias** en cada skill: `assets/`, `references/`,
  `scripts/` con `.gitkeep` (ver `sdd-verify-report-skill_clean_architecture.md` check #2).
- **Triggers primero en description** (son los que el agente ve en
  discovery; el body solo se carga si hay match).
- **Pass band explícito**: cada `## Scoring` cierra con "Pass band: N/N".
- **Project Anchors nunca duplica el ADR/AGENTS** — enlaza.

## Acceptance criteria

- [ ] Las 5 skills existen en `skills/<name>/SKILL.md`.
- [ ] Cada skill tiene subcarpetas `assets/`, `references/`, `scripts/` con `.gitkeep`.
- [ ] Cada frontmatter `description` empieza con `Trigger:` o frases
      equivalentes y lista los disparadores principales.
- [ ] Cada skill tiene `## Core Principle`, `## Scoring`, secciones
      numeradas y `## Project Anchors`.
- [ ] El usuario aprueba la primera skill (swagger-contracts) como
      referencia de patrón antes de delegar las restantes.
- [ ] Ningún skill duplica párrafos enteros de un ADR/AGENTS — enlaza.

## Checklist (tasks)

| ID | Task | Status |
|----|------|--------|
| T1 | Validar patrón con `swagger-contracts` (extracción de §4) — 218 líneas, patrón OK | ✅ |
| T2 | Crear `tdd-strict` (extracción de §5) — 221 líneas, mismo patrón | ✅ |
| T3 | Crear `erp-gateway-naming` (resumen de ADR-008) — 201 líneas, patrón OK | ✅ |
| T4 | Crear `truncation-policy` (resumen de ADR-009) — 216 líneas, patrón OK | ✅ |
| T5 | Crear `vo-construction` (resumen de ADR-007 + ADR-011) — 270 líneas, patrón OK; el writer verificó la convención real contra `Country.java` y corrigió `ofBypass(...)` → `create(...)` + `new X(...)` bypass (más fiel a ADR-007 §3.4 y al código) | ✅ |
| T6 | Verificar formato de las 5 skills con el spec de `skill_clean_architecture` (frontmatter / secciones / subcarpetas / pass band) — todas verificadas; pass band y subcarpetas alineados con `clean-architecture` v1.1 | ✅ |

## Verification

- `wc -l skills/<name>/SKILL.md` — entre 180 y 295 líneas (rango
  operativo actual del proyecto; clean-architecture v1.1 tiene 295).
- `grep -E '^## (Core Principle|Scoring|Project Anchors)$' skills/<name>/SKILL.md`
  — tres líneas (el $ ancla al final exacto, sin número).
- `grep -E '^### [0-9]+\.' skills/<name>/SKILL.md` — al menos 3 secciones numeradas.
- `test -d skills/<name>/{assets,references,scripts}` — exit 0 los tres.
- Frontmatter abre y cierra con `---`.

## Evidence

- Commit del feature doc: pendiente.
- Commits de las 5 skills: pendientes.

## Next step (este feature doc)

Tras T1 (swagger-contracts validado), delegar T2-T5 a un writer con
instrucciones explícitas del patrón (link a clean-architecture como
referencia + tabla de tareas T2/T3/T4/T5). El usuario valida el patrón
en T1 antes de aprobar la delegación.