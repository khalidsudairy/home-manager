# Home Manager

An app to run a household in Saudi Arabia: household staff, expenses, assets, maintenance, service providers, staff tasks and inventory, across one or more properties (e.g. Home and Farm). Web app first, then iPhone and Android.

## Read first

- [`docs/FEATURES.md`](docs/FEATURES.md): the feature plan and every decision so far. It is the source of truth for scope.
- [`docs/DESIGN.md`](docs/DESIGN.md): look and feel (Airbnb-inspired, 8 accent colors, light/dark).
- [`docs/design/style-mockup.html`](docs/design/style-mockup.html): visual mockup of the style.

## Status

Planning. No app code yet. The tech stack in FEATURES.md is a proposal, not confirmed.

## Working with the owner

- The owner mostly works from their phone through Claude Code. Keep replies short and in plain language; avoid jargon.
- Sessions run in a temporary cloud container. Commit and push work to a branch and open a draft pull request before finishing, or it is lost.
- When the owner decides something, update `docs/FEATURES.md` (or `docs/DESIGN.md`) in the same pull request.
- Ask before adding scope the owner did not ask for; suggestions are welcome but should be offered, not assumed.

## Domain rules

- Money is in SAR. Use Saudi terms: iqama (residence permit), istimara (vehicle registration), Fahas (vehicle inspection), ZATCA e-invoice QR codes.
- Domestic workers fall under Saudi Arabia's Domestic Workers Regulation, not the general Labor Law. Never invent legal rules for the clearance letter or leave entitlements; check the current regulation and say where a rule comes from.
- Only Admins can see salaries, loans, staff documents and clearance letters. Staff only see staff features for the properties they work at.
- Arabic and English must both work, including right-to-left layout.
