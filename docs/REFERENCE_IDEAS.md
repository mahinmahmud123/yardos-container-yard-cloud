# Reference ideas

Last updated: 2026-12-06.

We looked at two products that sit close to our domain: YardSpot for yard operations and Fleetworthy for fleet compliance. The aim was not to copy a screen. It was to note which patterns make heavy operational software feel calm, and which ones we should leave out.

## What we actually opened

- `yardspot.com` redirected to a domain marketplace behind a Cloudflare check. No yard product UI was reachable, so there is nothing to imitate from that visit. The yard-specific ideas below come from common yard management practice and from our own dispatch flow, not from a YardSpot screen.
- `fleetworthy.com` loaded. The home page presented a white canvas, near-black text, a single red accent, bold sans-serif headings and a utility navigation bar about 71 px tall. The product menu grouped work into Asset Compliance, Driver Compliance, Safety, Toll Management, Weigh Station Bypass and Form 2290 Tax Filing. The page also used a short audience prompt (owner-operator versus larger fleet) and large proof numbers such as "Trusted by 90% of the Largest Fleets in North America".

## Patterns worth borrowing

### 1. Compliance is a product surface, not a settings page

Fleetworthy gives compliance its own place in the main navigation. That matches YARDOS: customs status, driver documents, safety checks, weighbridge limits and maintenance windows are daily work, not configuration. In D2 the governance and architecture views should look like operational consoles, and the new Part E modules should appear as first-class pages rather than hidden tabs.

### 2. A white or warm-paper canvas with one strong accent

The Fleetworthy page is mostly white with near-black type and red used sparingly for the logo, links and calls to action. The restraint makes dense content readable. We will use warm concrete paper as the page canvas, white for working surfaces, ink for text, and safety yellow or hazard orange only where the eye should stop: a primary action, a failed check, a hazard stripe in a page header.

### 3. Plain, high-contrast type

The reference site uses a modern sans-serif at large sizes and keeps body copy short. It does not rely on gradients, glass or glow. We will use Barlow Condensed for headings and stencil-like labels, IBM Plex Sans for body and controls, and IBM Plex Mono for container numbers, order IDs, ports and timestamps. Every text pair must reach 4.5:1 contrast.

### 4. Proof numbers beside the claim

"90% of the largest fleets" is a concrete number placed next to a trust claim. YARDOS already has better evidence: live instance counts, serving ports, hit rates, blocked requests and measured round trips. The Architecture Map and Governance Lab should put those numbers in a compact strip, not bury them in paragraphs.

### 5. Audience and role segmentation

Fleetworthy asks who the visitor is before showing the product. Our equivalent is role-based entry: operator, supervisor and administrator see the same shell but different permissions and default actions. The login screen can show the three demo roles as stencilled yard passes, which is more honest than a generic marketing hero.

### 6. Category cards with simple line icons

The reference groups products into cards with a single line icon and a short label. We will use the same economy in the dispatch side drawer and the Part E cards: one icon, one label, one status, one action. No illustrated scenes and no decorative photography.

### 7. Utility navigation, not a marketing header

Fleetworthy keeps search, phone and log in in the header. A control tower needs the same utility: page title, live clock, language switcher, connection state and user menu. The header should feel like a tool, not a landing page.

## Patterns we will not copy

- The cookie banner and audience modal interrupt the first visit. YARDOS should open directly into the login form or the operations board.
- The reference uses a red brand accent across links and buttons. We will keep red for danger and late containers so the colour keeps a single meaning.
- Large lifestyle photography is irrelevant to a yard supervisor under time pressure. Replace it with the yard plan, container plates and live numbers.
- Marketing copy with superlatives does not belong in the console. Use measured facts: 11 containers, 2 instances, 0.917 hit rate, 864 ms round trip.

## What this means for YARDOS

The interface should look like a well-kept operations office: warm paper, dark stencil type, one safety accent, real tables and a visible yard plan. The next document, `docs/DESIGN.md`, turns these observations into tokens and component rules for the D2 re-skin.
