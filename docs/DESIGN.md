# Design system: yard paint

Last updated: 2026-12-06.

This document defines the visual language for the D2 re-skin. It is a working spec, not a mood board. Every value below has a CSS custom property in `front-end/src/styles/tokens.css`, so the four views and the shared shell can be changed without inventing new colours or spacing.

The direction is warm industrial paint, not a dark control room. Pages look like a well-kept operations office: concrete paper, white work surfaces, dark stencil type, safety yellow for action and hazard orange for attention. There is no glow, glass, neon, gradient wash or emoji.

## Reference summary

We looked at Fleetworthy once. It uses a white canvas, near-black text, a single red accent, bold sans-serif headings and compliance grouped as a product area. We borrow the restraint, the plain high-contrast type and the idea that compliance is a first-class surface. We do not borrow the marketing photography, cookie banner or red brand accent, because red must stay reserved for danger in a yard console. `yardspot.com` was a parked domain during the visit, so no YardSpot screen informed this work. See `docs/REFERENCE_IDEAS.md` for the full notes.

## Palette

Light theme is the default. The contrast column is measured against the surface named in the last column, using the WCAG relative-luminance formula.

| Token | Hex | Use | Contrast |
| --- | --- | --- | --- |
| `--yard-paper` | `#F4F1EA` | Page canvas | 15.52:1 with ink |
| `--yard-surface` | `#FFFFFF` | Cards, tables, inputs | 17.51:1 with ink |
| `--yard-surface-alt` | `#EAE5DA` | Table header, quiet fill | 1.18:1 with paper, decoration only |
| `--yard-ink` | `#161A1D` | Headings, primary text | 15.52:1 on paper |
| `--yard-ink-soft` | `#3E464C` | Body copy | 8.52:1 on paper |
| `--yard-muted` | `#5C666D` | Metadata, captions | 5.21:1 on paper |
| `--yard-faint` | `#7A8389` | Disabled text only | 3.66:1 on paper, never body |
| `--yard-line` | `#D5D0C4` | Hairlines, table rules | Decoration only |
| `--yard-line-strong` | `#A9A294` | Input borders, secondary buttons | Decoration only |
| `--yard-yellow` | `#F2B705` | Primary action fill, hazard stripe | 9.63:1 with ink |
| `--yard-orange` | `#B34700` | Late containers, warnings, links | 4.88:1 on paper, 5.50:1 with white |
| `--yard-green` | `#2F6B4F` | In yard, healthy, pass | 5.58:1 on paper, 6.29:1 with white |
| `--yard-blue` | `#1F5C8B` | Reserved, information, focus | 6.29:1 on paper, 7.09:1 with white |
| `--yard-red` | `#B3261E` | Maintenance, failure, destructive | 5.79:1 on paper, 6.54:1 with white |
| `--yard-teal` | `#0F6B66` | Audit and secondary technical accent | 5.62:1 on paper, 6.33:1 with white |

Rules:

- Yellow is a fill colour, never a text colour on paper. Put ink on yellow.
- Red means danger, failure or maintenance. Do not use it for branding.
- Orange means attention or lateness, not general emphasis.
- Blue is the only allowed focus ring colour.
- `--yard-faint` is for disabled controls only. If text carries information, use `--yard-muted` or darker.

## Status and age

Container status uses a small square or dot plus a text label. Colour alone never carries meaning.

| Status | Token | Label |
| --- | --- | --- |
| `IN_YARD` | `--yard-green` | In yard |
| `RESERVED` | `--yard-blue` | Reserved |
| `DISPATCHED` | `--yard-orange` | Dispatched |
| `MAINTENANCE` | `--yard-red` | Maintenance |
| `OFF_DUTY` | `--yard-muted` | Off duty |

Days in yard uses a ring or a 4 px left stripe. The thresholds are fixed: green below 3 days, yellow from 3 to 7, orange from 7 to 14, red above 14. The numeral is always printed next to the colour.

## Typography

Load the fonts from `@fontsource` in D2, at the weights actually used:

```js
import '@fontsource/barlow-condensed/600.css'
import '@fontsource/barlow-condensed/700.css'
import '@fontsource/ibm-plex-sans/400.css'
import '@fontsource/ibm-plex-sans/500.css'
import '@fontsource/ibm-plex-sans/600.css'
import '@fontsource/ibm-plex-mono/400.css'
import '@fontsource/ibm-plex-mono/500.css'
import '@fontsource/ibm-plex-mono/600.css'
```

| Role | Family | Size | Weight | Notes |
| --- | --- | --- | --- | --- |
| Page title | Barlow Condensed | 36 to 48 px | 700 | Uppercase, tracking 0.01em |
| Section title | Barlow Condensed | 22 to 28 px | 600 | Uppercase |
| KPI value | IBM Plex Mono | 28 to 36 px | 600 | Tabular numerals |
| Table header | IBM Plex Sans | 11 px | 600 | Uppercase, tracking 0.08em |
| Body | IBM Plex Sans | 14 px | 400 | Line height 1.55 |
| Metadata | IBM Plex Sans | 12 px | 400 | `--yard-muted` |
| Container, order, port | IBM Plex Mono | 12 to 14 px | 500 | Never wrap a container number |
| Button label | IBM Plex Sans | 12 px | 600 | Uppercase, tracking 0.06em |

Do not use Barlow Condensed for sentences. It is for short labels and headings. Keep body lines between 60 and 80 characters.

## Space, shape and elevation

- Spacing follows the 4 px base: 4, 8, 12, 16, 20, 24, 32, 40, 48, 64.
- Every card, input, button, badge and plate uses a 4 px radius. No capsule buttons and no 12 px rounded cards.
- Borders are 1 px. Use `--yard-line` inside a surface and `--yard-line-strong` around inputs.
- Shadows are almost absent. Only the dispatch drawer and toast host use `--shadow-drawer` and `--shadow-toast`.
- No inner glow, no coloured outer glow, no glass blur.

## Layout

- Top bar height 64 px, sticky, white surface, 1 px bottom rule.
- Left rail width 236 px, paper background, 1 px right rule. Collapse below 960 px into a horizontal scroll row.
- Content uses a 12-column grid with 24 px gutters and a 1440 px maximum width.
- Page header holds the title, one sentence of context, the hazard stripe and the primary action. Nothing else.
- KPI strip is compact: five or six cells in one row, mono numerals, a small label and one delta or hint. It should not look like six hero cards.
- Tables are real tables. Header 36 px, rows 44 px, 1 px rules, hover uses `--yard-surface-alt`. Numbers align right, text left, status centred.
- The dispatch drawer slides from the right at 480 px wide on desktop and full width on mobile. It holds the form, the fee preview and the submit action. The page behind it does not blur.
- Governance panels read like console instruments: a label row, a large value, a short evidence line, two controls at most. No nested cards.
- The Architecture Map uses a flat diagram with straight 1 px connectors. No isometric boxes and no drop shadows.

## Component recipes

### Primary button

Ink text on `--yard-yellow`, 1 px ink border, 4 px radius, 36 px height, 12 px uppercase label. Hover darkens the fill to `#DDA600`. Active moves down 1 px. Disabled uses `--yard-surface-alt` with `--yard-muted` text.

### Secondary button

Transparent surface, 1 px `--yard-line-strong`, ink text. Hover fills with `--yard-surface-alt`.

### Danger button

White text on `--yard-red`. Used for cancel, reset and destructive governance actions only.

### Status badge

4 px radius, 1 px border in the status colour, soft tinted fill, 11 px uppercase mono or sans label. Always include the words, not only the dot.

### Container plate

White surface, 2 px ink border, 4 px radius, mono container number at 14 px, a small owner line at 11 px, and four 2 px bolt dots in the corners. The plate is a label, not a card. It does not cast a shadow.

### Hazard stripe

An 8 px band at the top of a page header only. Repeating 45 degree yellow and ink stripes. It must not appear inside cards, tables, drawers or the rail.

### Corrugated header

The page header background uses a flat repeating line pattern to suggest corrugated steel:

```css
background-image: repeating-linear-gradient(
  90deg,
  rgba(22, 26, 29, 0.035) 0 1px,
  transparent 1px 9px
);
```

This is a line texture, not a colour gradient. Keep the contrast of text on top at 4.5:1 or better.

### Governance console panel

One white surface, a 1 px rule under the label, a mono value at 28 px, an evidence sentence at 12 px, then a row of secondary controls. Sentinel, circuit breaker, cache and Nacos panels share this skeleton.

## Motion

- Hover and focus transitions run at 120 ms. Drawer and toast entry run at 160 ms.
- Animate opacity and transform only. Do not animate width, height or box-shadow.
- Respect `prefers-reduced-motion: reduce`: set animation and transition durations to 0.01 ms and skip the drawer slide.
- No parallax, no pulsing status dots and no ambient movement behind data.

## Accessibility

- Body text and controls meet 4.5:1. Large display text meets 3:1, but we aim for 4.5:1 anyway.
- Focus is always visible: `--focus-ring` with a 2 px offset. Never set `outline: none` without a replacement.
- Status is never colour-only. Pair the colour with a label and, where useful, an icon.
- The language switcher lists native names and keeps a visible label. It is not a flag row.
- Tables keep their header associations. The yard map has a keyboard list equivalent.
- Do not rely on hover to reveal essential information. Hover may add emphasis only.

## D2 change list

D2 applies these tokens to the shared shell, login, operations, governance and architecture views. It keeps routes, element ids used by tests, API calls and behaviour unchanged. It also replaces decorative icon drawings with `lucide` icons, removes horizontal overflow at 1280 px and 390 px, and checks the result with one screenshot per changed view.
