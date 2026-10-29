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

## 7. Checklist before delivering

- [ ] Every class, field and type drawn exists in the code (grep it once).
- [ ] Focal class on top, direct relations below, satellites below that.
- [ ] No connector crosses a box or a label.
- [ ] Multiplicities readable and not on the arrowhead.
- [ ] No `<foreignObject>`, no external fonts; font stack ends with `Helvetica, Arial, sans-serif`.
- [ ] File at `docs/design/<module>/<name>.svg`; row added to `docs/design/README.md`.
