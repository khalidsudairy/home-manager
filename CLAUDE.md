# Home Manager

An app to run a household in Saudi Arabia: household staff, expenses, assets, maintenance, service providers, staff tasks, inventory and home projects, across one or more properties (e.g. Home and Farm). Web app first, then iPhone and Android, from one Expo codebase.

## Read first

- [`docs/FEATURES.md`](docs/FEATURES.md): the feature plan and every decision so far. It is the source of truth for scope.
- [`docs/DESIGN.md`](docs/DESIGN.md): look and feel (Airbnb-inspired, 8 accent colors, light/dark). Tokens live in `src/theme/tokens.ts`; keep both in sync.
- [`AGENTS.md`](AGENTS.md): Expo-specific rules (Expo changes every SDK; check versioned docs, use `npx expo install`).

## Status

Every feature in FEATURES.md is built in the web app and works on sample data. Supabase sync, sign-in and server functions are written and switch on once the project keys are set. The live project exists (docs/SUPABASE_SETUP.md › Status). Database, storage and both functions are deployed. Sign-up, households, sync, staff logins and file uploads were tested live with the web app; the phone apps have not been run against it yet. Native apps live in `native/ios` (SwiftUI) and `native/android` (Compose) and could not be compiled in the cloud container.

## Code map

- `src/app/` — screens (Expo Router). `(tabs)/` holds Home, Staff, Expenses, Assets, Shopping (staff) and More. `staff/[id]/` holds the profile and its forms.
- `src/components/` — shared UI (`ui.tsx`), icons, forms, chart, tab bar.
- `src/data/` — types, Zustand store (persisted), sample data, hooks.
- `src/lib/` — pure logic with tests in `src/lib/__tests__`: dates, payroll, expenses, assets, staff extras, ZATCA receipt QR, name matching.
- `src/sync/` — Supabase client, sign-in, two-way sync of the `records` table, auto-correct.
- `src/i18n/` — English and Arabic strings (`strings.ts`, `strings-more.ts`); `useI18n()` gives `t`, plurals, money and dates.
- `supabase/` — database migration (tables + row-level security) and server functions (`staff-login`, `autocorrect`).
- `native/ios`, `native/android` — native apps sharing the same data contract (docs/DATA_MODEL.md).
- `scripts/build-preview.mjs` — turns the web export into one self-contained HTML page.

## Commands

- `npx tsc --noEmit` — type-check (run before every commit).
- `npm test` — unit tests (Vitest).
- `npx expo start --web` — run locally.
- `npm run build:preview` — web export + single-file preview in `preview/`.
- In cloud sessions `npx expo install` needs `EXPO_OFFLINE=1` (api.expo.dev is blocked).

## Working with the owner

- The owner mostly works from their phone through Claude Code. Keep replies short and in plain language; avoid jargon.
- Sessions run in a temporary cloud container. Commit and push work to a branch and open a draft pull request before finishing, or it is lost.
- When the owner decides something, update `docs/FEATURES.md` (or `docs/DESIGN.md`) in the same pull request.
- Ask before adding scope the owner did not ask for; suggestions are welcome but should be offered, not assumed.

## Domain rules

- Money is in SAR. Use Saudi terms: iqama (residence permit), istimara (vehicle registration), Fahas (vehicle inspection), ZATCA e-invoice QR codes.
- Domestic workers fall under Saudi Arabia's Domestic Workers Regulation, not the general Labor Law. Never invent legal rules for the clearance letter or leave entitlements; check the current regulation and say where a rule comes from.
- Only Admins can see salaries, loans, staff documents and clearance letters. Staff only see staff features for the properties they work at.
- Arabic and English must both work, including right-to-left layout. Every string goes through `src/i18n/strings.ts` in both languages.
- Sample people and numbers are invented; never present them as real records.
