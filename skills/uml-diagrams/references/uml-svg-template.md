# UML SVG skeleton — copy, adapt, done

The fastest path to a project-consistent diagram: copy this file, change the
boxes and the connectors, write it by hand. No generator, no script, no
validation loop — the owner validates.

## 1. Header, styles and canvas

```xml
<?xml version="1.0" encoding="UTF-8" standalone="no"?>
<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1500 950" width="1500" height="950"
     font-family="system-ui, -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif">

  <title>Subject — vision general</title>
  <desc>One paragraph: what the diagram shows and which module it belongs to.</desc>

  <defs>
    <marker id="arrow" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="9" markerHeight="9" orient="auto">
      <path d="M 0 0 L 10 5 L 0 10 z" fill="#475569"/>
    </marker>
    <marker id="uml-arrow" viewBox="0 0 12 12" refX="11" refY="6" markerWidth="10" markerHeight="10" orient="auto-start-reverse">
      <path d="M 1 1 L 11 6 L 1 11" fill="none" stroke="#475569" stroke-width="1.4"/>
    </marker>
    <marker id="uml-realize" viewBox="0 0 14 14" refX="13" refY="7" markerWidth="12" markerHeight="12" orient="auto-start-reverse">
      <polygon points="13,7 1,1 1,13" fill="#FFFFFF" stroke="#334155" stroke-width="1.4"/>
    </marker>
    <marker id="uml-inherit" viewBox="0 0 14 14" refX="13" refY="7" markerWidth="12" markerHeight="12" orient="auto-start-reverse">
      <polygon points="13,7 1,1 1,13" fill="#FFFFFF" stroke="#1F4F2A" stroke-width="1.4"/>
    </marker>
  </defs>

  <style type="text/css"><![CDATA[
    .canvas      { fill: #F8FAFC; }
    .box         { stroke-width: 2; }
    .box-root    { fill: #E0F2FE; stroke: #0284C7; }   /* aggregate root */
    .box-entity  { fill: #FEF9C3; stroke: #CA8A04; }   /* entity       */
    .box-vo      { fill: #F0FDF4; stroke: #16A34A; }   /* value object */
    .group       { fill: none; stroke: #D6DCE4; stroke-width: 1.2; stroke-dasharray: 6 5; }
    .group-title { font-size: 14px; font-weight: 700; fill: #4A5560; }
    .group-sub   { font-size: 11px; font-style: italic; fill: #8A939C; }
    .stereotype  { font-size: 11.5px; font-style: italic; fill: #64748B; }
    .title       { font-size: 16px; font-weight: 700; fill: #0F172A; }
    .title-ent   { font-size: 15.5px; font-weight: 700; fill: #713F12; }
    .title-vo    { font-size: 15.5px; font-weight: 700; fill: #14532D; }
    .attr        { font-size: 12px; fill: #334155; }
    .attr-sm     { font-size: 11.5px; fill: #334155; }
    .type-sm     { font-size: 10px; fill: #475569; }
    .sep         { stroke: #CBD5E1; stroke-width: 1; }
    .link        { fill: none; stroke: #475569; stroke-width: 1.8; }
    .card        { font-size: 12.5px; fill: #475569; }

    /* --- UML packages (architecture family) --- */
    .pkg-tab     { fill: #F8FAFC; stroke: #94A3B8; stroke-width: 1.2; }
    .pkg-body    { fill: #F8FAFC; stroke: #94A3B8; stroke-width: 1.2; }
    .pkg-title   { font-family: 'JetBrains Mono', Menlo, Consolas, monospace;
                   font-size: 12px; font-weight: 700; fill: #334155; }

    /* --- architectural roles (architecture family) --- */
    .box-arch    { stroke: #475569; stroke-width: 1.6; }
    .fill-ctrl   { fill: #F3E8FF; }   /* driving adapter / controller */
    .fill-usecase{ fill: #DBEAFE; }   /* application / use case / config */
    .fill-port   { fill: #E0F2FE; }   /* ports / interfaces / enums */
    .fill-shared { fill: #DCFCE7; }   /* shared kernel (shared.application) */
    .fill-domain { fill: #FEF3C7; }   /* domain aggregate / projections / errors */
    .fill-adapter{ fill: #F1F5F9; }   /* driven adapters / persistence */
    .title-arch  { font-size: 15.5px; font-weight: 700; fill: #0F172A; }
    .iface       { font-style: italic; }

    /* --- the four standard UML 2.5 connectors --- */
    .link-assoc   { fill: none; stroke: #334155; stroke-width: 1.6; }
    .link-dep     { fill: none; stroke: #475569; stroke-width: 1.6; stroke-dasharray: 6 4; }
    .link-realize { fill: none; stroke: #334155; stroke-width: 1.6; stroke-dasharray: 6 4; }
    .link-inherit { fill: none; stroke: #1F4F2A; stroke-width: 1.7; }
  ]]></style>

  <rect class="canvas" x="0" y="0" width="1500" height="950"/>
```

## 2. Class box anatomy

```xml
  <g id="box-id">
    <rect class="box box-vo" x="60" y="320" width="296" height="200" rx="10"/>
    <text class="stereotype" x="76" y="344">«Value Object»</text>
    <text class="title-vo" x="76" y="368">BoxName</text>
    <line class="sep" x1="72" y1="378" x2="344" y2="378"/>
    <text class="attr" x="76" y="400">- field : Type</text>
    <text class="attr" x="76" y="421">- optional : Optional&lt;Type&gt;</text>
  </g>
```

- `y` of the title row: `box.y + 48`; separator at `box.y + 58`; first attribute at
  `box.y + 80`; attribute line height `21`.
- Stereotype options: `«Aggregate Root»`, `«Entity»`, `«Value Object»`.
- A long generic type gets a smaller tspan so it never crosses the border:

```xml
    <text class="attr-sm" x="722" y="484">- tariffCode : <tspan class="type-sm">Optional&lt;TariffCode&gt;</tspan></text>
```

## 3. Connectors

Straight vertical run (the default — target directly under the source):

```xml
    <path class="link" d="M 208 200 L 208 318" marker-end="url(#arrow)"/>
    <text class="card" x="198" y="298" text-anchor="end">1</text>
```

Composition (4-vertex filled diamond at the **source** end, then the run):

```xml
    <polygon points="914,200 924,209 914,218 904,209" fill="#0284C7" stroke="#0284C7"/>
    <path class="link" d="M 914 218 L 914 318" marker-end="url(#arrow)"/>
    <text class="card" x="904" y="298" text-anchor="end">1..*</text>
```

- The diamond needs **four distinct vertices** (tip, side, back, side). Three gives
  a triangle, which does not read as UML composition.
- Multiplicity sits beside the target end, above the arrowhead, anchored `end`
  against the line so it never overlaps the box border.

## 4. Grouping frame (for a concept that is NOT a class)

```xml
  <g id="grp-name">
    <rect class="group" x="500" y="400" width="420" height="720" rx="12"/>
    <text class="group-title" x="516" y="424">ProductDetails</text>
    <text class="group-sub" x="516" y="442">no es un VO: cuatro value objects</text>
    <!-- real members as normal boxes inside the frame -->
  </g>
```

## 5. Two hard rendering rules

1. **Native `<text>` with explicit `x`/`y`. Never `<foreignObject>`.** Many viewers and
   rasterisers drop the embedded HTML and leave the boxes empty — the diagram then looks
   like a wireframe of nothing.
2. **No external or web fonts.** The stack ends with `Helvetica, Arial, sans-serif` so
   the file renders identically everywhere, offline, in a Markdown viewer and in a
   converter. Enums stay compact (stereotype + name + constants, no methods).

## 6. The plain-text layout proposal (before writing the file)

One short block, then wait for a quick "ok" or a correction:

```
SalesNote (aggregate root) — arriba, a todo el ancho
  |
  +-- DocumentDates, SalesCustomer, SalesNoteLine, DocumentTotals   (banda y=320)
        |
        +-- LineHierarchy, LineCommercialPricing                     (banda y=650)
SalesNoteLine: 11 atributos en 2 columnas -> ancho 395
```

## 7. UML package + class box with compartments (architecture family)

The tab width is computed from the title length: `width >= text_length * 8px + 40px`.
`*.infrastructure.erp.wingest` is 28 characters -> `28 * 8 + 40 = 264`, so a 280px tab
leaves a comfortable right margin. Leave a 50–60px corridor between adjacent packages.

```xml
  <!-- ERP package: tab 280px for a 28-character title -->
  <g id="pkg-wingest">
    <path class="pkg-body" d="M 40 120 L 40 100 L 280 100 L 280 120 L 1000 120 L 1000 640 L 40 640 Z"/>
    <path class="pkg-tab" d="M 40 120 L 40 100 L 280 100 L 280 120 Z"/>
    <text class="pkg-title" x="54" y="115">*.infrastructure.erp.wingest</text>

    <rect class="box box-arch fill-adapter" x="90" y="180" width="340" height="150" rx="8"/>
    <text class="stereotype" x="106" y="204">«Driven Adapter»</text>
    <text class="title-arch" x="106" y="228">WingestProviderGateway</text>
    <line class="sep" x1="102" y1="238" x2="418" y2="238"/>
    <text class="attr" x="106" y="260">+ save(provider : Provider,</text>
    <text class="attr" x="106" y="282">&#160;&#160;&#160;&#160;&#160;pmp : PaymentMethodProjection,</text>
    <text class="attr" x="106" y="304">&#160;&#160;&#160;&#160;&#160;pp : PostalCodeProjection) : Result</text>
    <text class="attr-sm" x="106" y="326">- jpaRepository : WingestProviderJpaRepository</text>
  </g>

  <!-- Shared kernel: its OWN package, never inside the ERP one -->
  <g id="pkg-shared">
    <path class="pkg-body" d="M 1060 120 L 1060 100 L 1240 100 L 1240 120 L 1460 120 L 1460 640 L 1060 640 Z"/>
    <path class="pkg-tab" d="M 1060 120 L 1060 100 L 1240 100 L 1240 120 Z"/>
    <text class="pkg-title" x="1074" y="115">shared.application</text>

    <rect class="box box-arch fill-shared" x="1080" y="180" width="360" height="150" rx="8"/>
    <text class="stereotype" x="1096" y="204">«Shared Kernel»</text>
    <text class="title-arch" x="1096" y="228">PaymentMethodLocator</text>
    <line class="sep" x1="1092" y1="238" x2="1428" y2="238"/>
    <text class="attr" x="1096" y="260">+ locate(name : String) : Result</text>
    <text class="attr" x="1096" y="282">+ locateByCode(code : String) : Result</text>
    <text class="attr-sm" x="1096" y="304">- gateway : ErpPaymentMethodGateway</text>
  </g>

  <!-- Class box with compartments: stereotype / name / attributes -->
  <g id="box-sync-provider">
    <rect class="box box-arch fill-usecase" x="420" y="300" width="340" height="190" rx="8"/>
    <text class="stereotype" x="436" y="324">«Use Case»</text>
    <text class="title-arch" x="436" y="348">SyncProviderUseCase</text>
    <line class="sep" x1="432" y1="358" x2="748" y2="358"/>
    <text class="attr" x="436" y="380">+ execute(dto : ProviderDto) : Result</text>
    <text class="attr" x="436" y="402">- gateway : ErpProviderGateway</text>
    <text class="attr" x="436" y="424">- cifValidator : CifValidatorPort</text>
    <text class="attr-sm" x="436" y="446">- locatePaymentMethodUseCase :</text>
    <text class="attr-sm" x="436" y="468">&#160;&#160;&#160;&#160;&#160;LocatePaymentMethodUseCase</text>
  </g>

  <!-- Interface name in italics; realization points AT the interface -->
  <g id="box-port-provider">
    <rect class="box box-arch fill-port" x="1060" y="700" width="400" height="130" rx="8"/>
    <text class="stereotype" x="1076" y="724">«interface»</text>
    <text class="title-arch iface" x="1076" y="748">ErpProviderGateway</text>
    <line class="sep" x1="1072" y1="758" x2="1448" y2="758"/>
    <text class="attr" x="1076" y="780">+ save(provider : Provider,</text>
    <text class="attr-sm" x="1076" y="802">&#160;&#160;&#160;&#160;&#160;pmp : PaymentMethodProjection,</text>
    <text class="attr-sm" x="1076" y="824">&#160;&#160;&#160;&#160;&#160;pp : PostalCodeProjection) : Result</text>
  </g>

  <!-- Dependency (dashed, open tip): consumer -> dependency -->
  <path class="link-dep" d="M 590 470 L 590 540 L 800 540 L 800 660" marker-end="url(#uml-arrow)"/>
  <text class="attr-sm" x="806" y="536">«uses»</text>

  <!-- Realization (dashed, hollow triangle) pointing AT the interface -->
  <path class="link-realize" d="M 260 330 L 1260 660 L 1260 700" marker-end="url(#uml-realize)"/>
  <text class="attr-sm" x="1270" y="678">«realizes»</text>

  <!-- Inheritance (solid, hollow triangle) pointing AT the superclass -->
  <path class="link-inherit" d="M 900 380 L 900 240 L 760 240" marker-end="url(#uml-inherit)"/>
  <text class="attr-sm" x="770" y="234">«extends»</text>
```

Notes:

- Never write a raw `&`, `<` or `>` inside a `<text>` node. `Result<ProviderDto, ProviderSyncError>`
  becomes `Result` or `Result [ProviderDto, ProviderSyncError]`, and a title like
  `Provider & Customer` becomes `Provider and Customer`. A raw `&` raises
  `xmlParseEntityRef` the moment a browser parses the file.
- Realization (`--|>`) points **from the adapter/implementation to the interface**.
- Inheritance (`—|>`) points **from the subclass to the abstract/parent class**.
- Dependency (`-->`) points **from the consumer to the dependency**.

## 8. UML 2.5 legend (copy into every architecture diagram)

```xml
  <g id="legend">
    <rect class="box box-arch" x="40" y="700" width="560" height="210" rx="8" fill="#FFFFFF"/>
    <text class="title-arch" x="60" y="730">Leyenda UML 2.5</text>
    <line class="sep" x1="56" y1="740" x2="580" y2="740"/>

    <path class="link-assoc" d="M 70 772 L 160 772" marker-end="url(#uml-arrow)"/>
    <text class="attr-sm" x="176" y="777">asociación / invocación</text>

    <path class="link-dep" d="M 70 806 L 160 806" marker-end="url(#uml-arrow)"/>
    <text class="attr-sm" x="176" y="811">dependencia (usa / @Bean / selects)</text>

    <path class="link-realize" d="M 70 840 L 160 840" marker-end="url(#uml-realize)"/>
    <text class="attr-sm" x="176" y="845">realización (implements) — hacia la interfaz</text>

    <path class="link-inherit" d="M 70 874 L 160 874" marker-end="url(#uml-inherit)"/>
    <text class="attr-sm" x="176" y="879">herencia (extends) — hacia la superclase</text>
  </g>
```

## 9. Checklist before delivering

- [ ] Every class, field and type drawn exists in the code (grep it once).
- [ ] Focal class on top, direct relations below, satellites below that.
- [ ] No connector crosses a box or a label.
- [ ] Multiplicities readable and not on the arrowhead.
- [ ] No `<foreignObject>`, no external fonts; font stack ends with `Helvetica, Arial, sans-serif`.
- [ ] File at `docs/design/<module>/<name>.svg`; row added to `docs/design/README.md`.
- [ ] `xmllint --noout <file>.svg` exits 0 — no raw `&`, `<` or `>` in any `<text>` or `<title>` node
      (generics written as `[T, E]`, titles use `and` instead of `&`).
- [ ] Every `pkg-tab` is wide enough for its title: `width >= text_length * 8px + 40px`.
- [ ] `shared.application` (locators, strategies, ports) sits in its own UML package, never inside
      `*.infrastructure.erp.wingest`; the ERP package is annotated with `erp.adapter=wingest`.
- [ ] Arrow directions are correct: `--|>` (realization) points at the interface, `—|>` (inheritance)
      points at the superclass, `-->` (dependency) points at the dependency.
- [ ] Adjacent packages keep a 50–60px corridor and every `marker-end` has a straight entry run of 40px.
