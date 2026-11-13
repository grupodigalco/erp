---
name: uml-diagrams
description: >
  Generate UML class diagrams as native, hand-written SVG for the bridge's
  domain modules, faithful to the real code and readable at a glance. Load
  when the user asks for a UML, a class diagram, an aggregate diagram, a
  domain model diagram, an entity/value-object diagram, or a diagram in SVG;
  when redrawing an existing diagram in docs/design/; or when deciding the
  scope, layout, or visual vocabulary of such a diagram. Trigger phrases:
  UML, class diagram, diagrama de clases, diagrama UML, aggregate diagram,
  diagrama de agregado, domain model diagram, diagrama de dominio, entity
  diagram, value object diagram, SVG diagram, diagrama SVG, overview diagram,
  SalesNote diagram, model diagram, class box, cardinality, composition
  diamond.
license: Apache-2.0
metadata:
  author: gentle-ai
  version: "1.1"
---

# UML Diagrams (erp bridge)

> When to activate: the user asks for a UML / class diagram / domain model diagram of a module, aggregate or value object; an existing diagram in `docs/design/` must be redrawn; a diagram must be split, merged or re-scoped; the visual vocabulary (palette, box anatomy, connectors, cardinalities) of a new diagram must be chosen.

## Core Principle

A UML diagram is a **view of the code that already exists**, never a design sketch of something wished for. Every class, field, type and multiplicity drawn comes from the real source: if the domain has no `DocumentIdentifier` value object, the diagram does not show a `DocumentIdentifier` class — it shows the three value objects that really compose the identity. The diagram is also a **complete view of the flow at one level of abstraction**: it carries every participant the flow needs — ports, adapters, the aggregate, the public APIs of the collaborating modules — while the structural noise (mappers, auxiliary DTOs, internal value objects) is collapsed into the box that owns it. The density is controlled by the level of abstraction, never by shrinking the font and never by silently dropping real participants. Delivery is **fast and iterative**: agree the scope with the user in one exchange, write the SVG by hand, and let the user validate — do not spend the budget on self-validation loops.

## Scoring

Score each diagnostic 0 (fail) / 1 (warn) / 2 (pass). Pass band: **7/7**.

| # | Diagnostic | Pass criterion | How to verify |
|---|------------|----------------|---------------|
| 1 | Diagram shows a class, field or type that does not exist in the code | Every drawn name is greppable in the module's `domain/` (or in `shared/domain/valueobjects/`) | `grep -rn "class <Name>\|record <Name>\|enum <Name>" <module>/src/main/java` returns a hit for every box |
| 2 | One diagram carries several unrelated foci, or a secondary relation forces connectors across the main flow | One focus per diagram; secondary collaborators are collapsed as attributes unless a detail view is requested | Read the diagram: every box serves the question it answers, and no connector crosses the main flow |
| 3 | Layout is not top-down (focal class not on top) | Focal class on top; its direct relations in a band below; satellites of those below that | Read the coordinates: focal class has the smallest `y` |
| 4 | Connectors zigzag, cross each other, overlap text, or arrows lack a legible head | Straight runs or one clean orthogonal elbow; no line crosses a box or a label | Render once and look; arrowheads are `marker-end` triangles, composition is a **4-vertex** filled diamond |
| 5 | The level of detail or the layout was decided unilaterally by the agent | Scope **and** layout proposed in plain text and confirmed by the user before the SVG was written | The turn before the file was written contains the plain-text proposal and the user's answer |
| 6 | Diagram is not registered in the diagram index nor recorded in the ODD feature document | A row in `docs/design/README.md` and evidence in the ODD doc | `grep -n "<file>.svg" docs/design/README.md` and the ODD document both hit |
| 7 | Diagram embeds HTML (`<foreignObject>`) or depends on an external / web font | Native `<text>` with explicit `x`/`y`; the font stack ends with universal fallbacks (`Helvetica, Arial, sans-serif`) | `grep -n "foreignObject\|@import\|woff" <file>.svg` returns nothing |

**Pass band: 7/7.** Anything below is a reject before delivery. Re-run after every redraw.

### 1. Scope and granularity of the diagram

**Core concept:** one diagram answers one question. The question decides the participants, the level of detail and the file name — not the other way round. There is **no fixed cap on the number of boxes**: a diagram is complete when it carries every participant the flow needs, and its complexity is controlled by the **level of abstraction** it chooses, never by cutting real structure away to fit a budget.

**Granularity — the default is General; Detail is drawn on request:**

- **General (architecture / full-flow view — the default).** Draw every principal participant of the use case: the driving adapter, the use cases, the inbound and outbound ports, the driven adapters, the domain aggregate, and the public APIs of the collaborating modules. **Do not draw structural noise.** Secondary collaborators — mappers, auxiliary DTOs, internal value objects, enum vocabularies — are **not** independent boxes with their own connectors; they appear as attributes or internal dependencies of the class that owns them (`- mapper: SalesNoteDtoMapper` in the attribute compartment) or as compact notes.
- **Detail (specific / zoom view).** Only when the user explicitly asks for a detail view of one component or subflow are the types the general view collapsed — internal VOs, enums, secondary collaborators — expanded into external boxes with their own relations.

**Readability wins over the completeness of the graph.** When showing a secondary relation would force a connector to cross the main flow in a general view, collapse it as an internal attribute instead of adding a connector that muddies the graph: the relation stays in the diagram, only the arrow disappears. Splitting into a detail view is the remedy when the **user** asks for it, never an automatic escape from a diagram that got busy.

| Question the diagram answers | Typical focal class | Participants drawn | Attribute detail |
|---|---|---|---|
| What is the shape of the aggregate? | the aggregate root | the aggregate, its entities and the VOs that compose it | names only, or a short list on the root |
| How is one side of the document built? | the focal VO / entity | the focal type, the collaborators it owns and the ports it uses | names + types |
| How does a rule hold across objects? | the rule owner | the owner and the types it judges | names + types + multiplicities |

**Why this works:** the reader needs the whole flow, not a curated excerpt — a diagram that omits a port or an adapter makes the architecture look simpler than it is. The noise is removed by **collapsing internal types into the box that owns them**, which keeps every participant of the flow while the labels stay readable and the main path stays traceable.

**Anti-patterns:**

- ❌ Drawing every internal type of every collaborator as its own box — the graph becomes unreadable and the main flow disappears. Collapse them as attributes of their owner.
- ❌ Inventing a box budget and dropping real participants to fit it — the diagram then lies about the structure. Reduce the noise, not the structure.
- ❌ Adding a secondary connector that crosses the main flow to show a marginal relation — collapse it as an internal attribute instead.
- ❌ Reusing an existing diagram's layout for a different question without re-checking the participants and their relations.
- ❌ Silently deciding the level of detail ("I assumed you wanted the full model") — that decision belongs to the user.

### 2. Fidelity to the code

**Core concept:** the diagram is a projection of the source, not an idealization of it. Names, types, multiplicities and optionality are copied from the code.

| In the code | In the diagram |
|---|---|
| `record SalesCustomer(Code code, TradeName tradeName)` | box `SalesCustomer` with `- code : Code` and `- tradeName : TradeName` |
| `Optional<AgentName> commercialAgent` | `- commercialAgent : Optional<AgentName>` |
| `List<SalesNoteLine> lines` | `- lines : List<SalesNoteLine>` |
| three VOs composing an identity, no identity VO | the three real VOs — **never** a fictional `DocumentIdentifier` class |
| a VO that lives in `shared/domain/valueobjects/` | referenced as the attribute type; drawn as its own box only when it is part of the diagram's question |

**Why it works:** the diagram's whole value is that a reader can trust it as a map of the code. One invented class or one renamed field makes the reader distrust every other box on the sheet — and the reader has no cheaper way to check than opening the source.

**Anti-patterns:**

- ❌ Inventing a plausible class name because the concept "feels like" a type (`DocumentIdentifier`, `ProductDetails` as real VOs).
- ❌ Renaming real fields for readability (`customerId` for `code`, `grossAmount` for `taxableBase`).
- ❌ Showing a type from `shared/` as if it were owned by the module under study.

> **Rule for a concept that is not a class.** When the domain has no type for a group of concepts, draw the real members and label the *group* with a dashed frame plus an explicit note ("no existe un VO 'X': son N value objects"). A grouping frame is not a class and must never look like one.

### 3. Layout — top-down

**Core concept:** the focal class sits on top; its direct relations form a band below; the satellites of those sit below that. Three levels maximum.

```
        ┌──────────────────────────────┐
        │   SalesNote  «Aggregate Root»│      ← focal class, full width
        └──────────────────────────────┘
             │        │        │
   ┌─────────┴──┐ ┌───┴────┐ ┌─┴────────────┐
   │DocumentDates│ │SalesNote│ │DocumentTotals│      ← direct relations
   └────────────┘ │  Line   │ └──────────────┘
                  └────┬────┘
              ┌────────┴────────┐
              │LineHierarchy     │                ← satellites of the relation
              └─────────────────┘
```

**Why it works:** the reader's eye follows the same direction as the dependency (focal → direct → satellite), so the hierarchy is readable without reading a single label. It also keeps connectors short and vertical, which is what makes a hand-written SVG fast to produce and hard to get wrong.

**Rules:**

- The focal class goes **top-centre**; the left, right and bottom of the canvas are free for its relations when the band below does not fit.
- Connectors are **straight vertical runs** whenever the target sits directly under the source; at most **one orthogonal elbow** otherwise. No zigzags, no overlapping runs, no line crossing a box or a label.
- Composition is a **filled diamond with four vertices** at the source end; a plain arrow means a plain association. Multiplicities (`1`, `0..1`, `0..*`, `1..*`) sit next to the target end, clear of the arrowhead and of the box border.

**Anti-patterns:**

- ❌ A radial layout with the focal class in the centre and satellites in every direction — hard to scan, and every connector becomes a different length.
- ❌ A connector that crosses a box to reach its target.
- ❌ A three-vertex "diamond" (a triangle pointing at the target) — it does not read as UML composition.

### 4. Visual vocabulary

**Core concept:** one palette, one box anatomy, one typography across every diagram of the project. A reader who knows one diagram knows all of them.

| Element | Specification |
|---|---|
| Canvas | `#F8FAFC`, flat |
| Aggregate root box | fill `#E0F2FE`, stroke `#0284C7` |
| Entity box | fill `#FEF9C3`, stroke `#CA8A04` |
| Value object box | fill `#F0FDF4`, stroke `#16A34A` |
| Box anatomy | stereotype (italic, 11.5 px) → name (bold, 15.5–16 px) → separator → attributes (11.5–12.5 px) |
| Typeface | `system-ui, -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif` |
| Connectors | 1.8 px `#475569`, `marker-end` filled triangle; composition diamond `#0284C7` |
| Multiplicities | 12.5 px `#475569`, beside the target, above the arrowhead |
| Grouping frame | dashed `#D6DCE4`, title 14 px bold + optional italic subtitle |

**Hard rules (never break these):**

- Text is **native SVG**: `<text x="..." y="...">` with explicit coordinates. **Never `<foreignObject>`** — most viewers and rasterisers silently drop it and leave empty boxes.
- **No external or web fonts.** The stack ends with universal fallbacks (`Helvetica, Arial, sans-serif`), so the diagram renders the same in a browser, in a Markdown viewer and in a converter.
- **Enums are compact**: stereotype, name and constants — no methods, no attributes.

Copy-paste skeleton: [`references/uml-svg-template.md`](references/uml-svg-template.md).

**Anti-patterns:**

- ❌ A second palette introduced "for this diagram only".
- ❌ Attribute text at 9–10 px to fit a crowded box — widen the box or collapse the noise into attributes; a detail view only on request.
- ❌ Type text overflowing the box border — shorten it with a smaller `<tspan>` for the generic part, or widen the box.

### 5. Speed, interaction and validation

**Core concept:** the owner validates the diagram, not the agent. The agent's budget goes into **fidelity and readability**, not into self-verification loops.

**Protocol:**

1. **Propose the layout in plain text, then write.** One short block: the focal class, the boxes under it, their bands and the connectors — an ASCII sketch is enough. Ask for a quick confirmation and wait for it; a single "ok" or one correction is all it takes. This round-trip is where the user steers the diagram, and it is far cheaper than redrawing it. Do not ask about palette or typography — those are already fixed by §3 and §4.
2. **Write the SVG by hand.** A hand-written SVG is faster to produce and easier to adjust than a generator, and it is what the owner edits afterwards.
3. **One sanity pass, no loop.** Parse the XML once (or render once) to catch a broken file, then deliver. Do **not** iterate on renders, do not write geometry checkers, do not re-verify names against the source more than once.
4. **Hand it over.** The owner reviews the diagram and asks for the changes they want. Each request is a small, cheap edit — not a redesign.

**Why it works:** the owner is the only one who knows what the diagram is for. A validation loop run by the agent optimizes for "no overlapping pixels", while the owner's feedback optimizes for "answers my question". The second one is the goal; the first is a means that the owner can do faster.

**Anti-patterns:**

- ❌ Generating the diagram first and presenting it as final — the owner then has to unpick decisions they never asked for.
- ❌ Spending the turn on automated overlap detection, PNG renders and repeated passes while the content stays unconfirmed.
- ❌ Rewriting a whole diagram because one box must move.

### 6. Placement and bookkeeping

**Core concept:** diagrams live with their module and are indexed, so they are found and kept current.

| Item | Rule |
|---|---|
| Path | `docs/design/<maven-module>/<subject>.svg` — one directory per module, e.g. `docs/design/sales/` |
| Index | one row in `docs/design/README.md` (module, file, what it shows) |
| Evidence | the ODD feature document records the file list and the verification performed |
| Companion doc | when a diagram documents a design, the Markdown document links to it |

**Why it works:** `docs/design/README.md` is the only door into the diagram set; a diagram that is not indexed does not exist for the next reader. Keeping the directory per module keeps the set navigable as the project grows.

**Anti-patterns:**

- ❌ A diagram filed under another module's directory.
- ❌ A new diagram with no row in `docs/design/README.md`.
- ❌ A diagram that supersedes another without deleting or clearly marking the old one.

## Project Anchors

> If `AGENTS.md` or any ADR contradicts this skill, **the docs win**. This skill is the operative encoding; the docs are the truth.

Canonical sources this skill defers to (do NOT duplicate their content here — link only):

- **`AGENTS.md §3`** — *Code conventions* — the rule that identifiers, comments and literals are in English, which is why a diagram shows real code names verbatim and never a translated or invented alias.
- **`AGENTS.md §4`** — *API documentation* — the sibling rule of "the artifact states the contract"; a diagram states the structure of the code the same way.
- **`AGENTS.md §7`** — *Living documentation* — the rule that a decision not captured in an ADR does not exist; the same applies to a diagram that contradicts the code.
- **`docs/design/README.md`** — the diagram index: one directory per Maven module, the format of a diagram row, and the `.svg` vs `.excalidraw.md` split (SVG is the frozen, hand-edited artifact).
- **`skills/vo-construction/SKILL.md`** — the two-path construction convention; a diagram of a VO shows its components as they are, including which are optional.
- **`skills/clean-architecture/SKILL.md`** — the layer rules; a diagram may not draw an infrastructure type as if it were a domain type.
- **`docs/architecture/adr/ADR-024-english-only-codebase-language-convention.md`** — the language convention the diagram's labels follow.

If a new ADR changes how diagrams are produced (palette, placement, mandatory views), this skill's anchors update; the scoring rubric is a *checklist* derived from those docs, not an alternative source of truth. When the docs change, re-run `sdd-verify` against this skill using the same spec format as `sdd-verify-report-skill_clean_architecture.md`.
