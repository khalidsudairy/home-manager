# Home Manager for iPhone and iPad

Native SwiftUI app, designed for iOS 26 (Liquid Glass). It shares the data contract in
[`docs/DATA_MODEL.md`](../../docs/DATA_MODEL.md) with the web app, so both read and write the same
Supabase `records`. Without Supabase keys it runs offline on the sample household.

> Written in a Linux container with no Xcode, so it has **never been compiled**. The logic was
> cross-checked against the TypeScript (`src/lib/payroll.ts`, `dates.ts`) by running the same test
> cases, and the code was reviewed by hand. Expect a short round of fixes on the first build; the
> likely spots are listed under [Unverified APIs](#unverified-apis).

## Open it

```bash
brew install xcodegen
cd native/ios
xcodegen            # writes HomeManager.xcodeproj and HomeManager/Info.plist
open HomeManager.xcodeproj
```

Needs Xcode 26 (iOS 26 SDK, Swift 6). Pick your team under *Signing & Capabilities*, then run the
`HomeManager` scheme on an iPhone or iPad simulator. **⌘U** runs the unit tests (Swift Testing).

There are no third-party packages. Supabase is reached with `URLSession`, and local data lives in
SwiftData.

## Connect Supabase

Keys are empty by default (the app shows the sample household, and any email and password sign in).
To connect, create `native/ios/Config.local.xcconfig` (git-ignored):

```
SUPABASE_URL = https:/$()/YOUR-PROJECT.supabase.co
SUPABASE_ANON_KEY = eyJhbGciOi...
```

`$()` stops xcconfig from reading `//` as a comment. `YOUR-PROJECT.supabase.co` without `https://`
also works. Run `xcodegen` again only if you changed `project.yml`; keys are read at build time from
Info.plist (`SUPABASE_URL`, `SUPABASE_ANON_KEY`).

With keys set:

- **Admins** sign in with email and password. A login with no household gets *Set up your
  household*: create one (`rpc/create_household`, which also adds a Home property and the built-in
  expense categories) or join with an invite code (`rpc/accept_invite`).
- **Staff** sign in with username + 6-digit PIN; the app uses `<username>@staff.home-manager.invalid`
  as the email. Admins create, reset or remove staff logins from a staff profile (**+** menu ›
  *Staff login*), which calls the `staff-login` edge function.
- Appearance (accent and mode) is saved to `user_settings`.
- Signing out pushes pending changes, then removes that household's data from the device.

## How it works

| Layer | Folder | Notes |
|---|---|---|
| Models | `HomeManager/Models` | Codable structs for every collection in `src/data/types.ts` (camelCase, `YYYY-MM-DD`, `YYYY-MM`, SAR numbers). Renamed in Swift only: `Category` → `ExpenseCategory`, `Store` → `Shop`, `Subscription` → `SubscriptionItem`, `Alert` → `StaffAlert`. Unknown enum values from a newer app decode to a fallback (`other`, …) instead of failing. |
| Logic | `HomeManager/Logic` | `Dates` and `Payroll` are line-by-line ports of `dates.ts` and `payroll.ts` (pure, string dates, integer day numbers, so no time-zone or Hijri-calendar surprises). `Seed` ports `seed.ts`; `SeedExtras` adds sample expenses, assets, jobs, providers, projects, stock and shopping. `Reminders` holds asset/maintenance reminders and small expense/asset math. |
| Storage | `Services/Storage` | **SwiftData, local store only** (`ModelConfiguration(cloudKitDatabase: .none)`, no iCloud entitlements). One `RecordEntity` per Supabase record: `collection`, `recordID`, raw `json`, `serverUpdatedAt`, `dirty`, `deleted`, `changeSeq`. The UI reads decoded structs from `HouseholdStore.data`. |
| Unknown fields | `Models/JSONValue.swift` | Saving a model merges it over the stored JSON (`UnknownFields`), so fields a newer web/Android version added are kept, including inside nested objects. Records of unknown collections are stored and kept untouched. |
| Store | `Services/HouseholdStore*.swift` | `@Observable @MainActor`. `save(_:)` / `delete(_:)` update memory and SwiftData and mark the row dirty; domain actions (`markPaid`, `addRaise`, `addLoan`, `extendContract`, `completeJob`, `setQuantity`, `finishStockCheck`, …) build on them. |
| Supabase | `Services/Supabase` | `SupabaseClient` is a small `actor` on URLSession: GoTrue (`/auth/v1/token?grant_type=password|refresh_token`, `/recover`, `/logout`), PostgREST (`/rest/v1/...`), RPC, Edge Functions (`/functions/v1/<name>`) and Storage (`/storage/v1/object/household-files/<path>`). Headers `apikey` + `Authorization: Bearer`. Tokens in the Keychain (this device only), refreshed a minute before expiry, one retry after refresh on 401, concurrent refreshes share one request. Typed `SupabaseError`. |
| Sync | `Services/SyncService.swift` | DATA_MODEL.md › Sync: push dirty rows (`POST /rest/v1/records?on_conflict=household_id,collection,id`, `Prefer: resolution=merge-duplicates,return=minimal`, batches of 500, deletes as `deleted: true` with last data), then pull `updated_at > since` ordered by `updated_at`, 1000 at a time, cursor per household. A pulled row never overwrites an unpushed local change; that change is pushed next and the last write wins. Runs 2 s after a change, when the app becomes active, and on pull-to-refresh. |
| Files | `Services/FileService.swift` | Picked, imported or scanned files are saved in Application Support/Files (complete file protection) and uploaded to `<household>/staff/<staffId>/…` or `<household>/assets/<assetId>/…`; `StaffDocument.path` is set after upload. Tapping a document opens Quick Look, downloading it first if this device doesn't have it. |
| Design system | `HomeManager/DesignSystem` | Tokens from DESIGN.md: neutrals, status colors, 8 accents with light/dark values (`AccentKey`), radii, spacing. System font (SF / SF Arabic) with Dynamic Type; tabular digits for amounts. |
| Strings | `Resources/Localizable.xcstrings` | Generated, see below. |

### Text and languages

`Localizable.xcstrings` (English + Arabic) is **generated** from the web's `src/i18n/strings.ts` and
`strings-more.ts`, plus `Scripts/ios_strings.json` for iOS-only text:

```bash
cd native/ios
python3 Scripts/gen_strings.py --check   # rewrites the catalog and checks every key used in Swift
```

Keys and `{name}` placeholders are the web's; plurals use the web's `_one/_two/_few/_many/_other`
keys and the same Arabic plural rules (`L.plural`). Edit the web strings (or `ios_strings.json`) and
re-run the script rather than editing the catalog in Xcode.

The language follows the **system per-app language** (iOS Settings › Apps › Home Manager ›
Language); Settings › Language explains this and links there. Arabic switches the layout to
right-to-left automatically. Dates are always Gregorian with Latin digits (the root view sets a
Gregorian calendar and `numbers=latn` locale, so Saudi devices set to Hijri still show Gregorian);
the iqama expiry also shows the Umm al-Qura Hijri date.

## What's built

**Shell**
- `TabView` with the `Tab` API: Home, Staff (Admins only), Expenses, Assets, More.
  `.tabViewStyle(.sidebarAdaptable)` (sidebar on iPad and wide windows) and
  `.tabBarMinimizeBehavior(.onScrollDown)`. Selected tab is per window (`@SceneStorage`), so
  multiple iPad windows and Stage Manager work.
- Staff, Expenses, Assets and More use `NavigationSplitView`: list + detail side by side on regular
  width, a normal stack on iPhone. Layouts use size classes and readable widths, nothing device-specific.
- **Switch location**: one toolbar `Menu` (current property icon + name + chevron) next to the
  profile button on Home, and on Staff, Expenses, Assets, Shopping and Stock. Lists *All* and each
  property with a checkmark on the current one, plus *Add property* for Admins. Hidden when there's
  only one property. The choice is global.
- Sign-in (Admin email + password, Staff username + PIN, password reset email), household setup.

**Home** — greeting, *Needs attention* cards (unpaid salaries from the 25th and earlier unpaid
months; iqama, passport and contract within 60 days or past; vehicle istimara, insurance, Fahas, oil
change and warranty within 60 days; maintenance due within 14 days), horizontal cards on iPhone and a
grid on iPad; *This month*: payroll, salaries paid, loans outstanding, spending. Staff logins see
their shopping and stock summary instead.

**Household staff (complete)**
- List with summary strip (payroll, working, unpaid this month), alert badges, search, swipe to mark
  paid, context menu (pay, call), former staff section.
- Profile: gradient hero with avatar under a transparent bar (title fades in on scroll), stat strip,
  segmented Pay / Raises / Loans / Benefits / Papers, floating Liquid Glass *Mark paid* bar.
- Pay: months by year with paid/unpaid, net breakdown, year/lifetime/total-cost totals.
- Raises: Swift Charts step chart (area + step line + points) and the list of levels with % change.
- Loans: cards with repayment progress and payback month; deductions.
- Benefits: total and list.
- Papers: iqama (with Hijri date), passport, contract with extensions, expiry badges; documents with
  expiry badges and Quick Look.
- Sheets: mark paid (with breakdown, mark unpaid), add raise, loan (with payback preview), deduction,
  benefit, document (VisionKit scanner → PDF, PhotosPicker, Files), extend contract, add/edit staff,
  staff login.

**Settings** — account card, properties (+ add), Appearance (3 mode cards with mini previews, 4×2
accent swatches, live preview with a switch and primary button), Language, sync status / sync now /
pending changes (when connected), reset sample data (preview), sign out.

**Simpler first versions**
- Expenses: grouped by month with totals, this month's category bar chart, search, add/edit
  (amount, date, store, category auto-filled from the store, property, method, note), typed new
  stores matched against existing names and aliases, approve/reject staff expenses (staff expenses
  are `pending` and don't count in totals), stores list with icon/color/default category.
- Assets: grouped by type plus wishlist, status and reminder badges, detail with warranty, vehicle
  papers, mileage and oil change, driver, spare parts, price, estimated value and total cost (Admins
  only; prices live in `asset_costs`), fines and accidents, maintenance jobs, documents; add/edit;
  log mileage / oil change.
- More › Maintenance (due first, mark done with cost and provider, recurring jobs move their next
  due date, history), Service providers (rating, call, jobs, total spent), Projects (budget vs spent
  from linked expenses, quotes, accept), Stock (−/+ steppers, *Count stock now* screen that saves a
  `stock_checks` record), Shopping list (quick add, tick off, clear bought, "Stock checked 2 hours ago
  by Lakshmi"). When a stock item drops to its low level it goes on the shopping list once.

**Tests** (`HomeManagerTests`, Swift Testing): dates, payroll, alerts (25th rule, 60-day window,
sort order), seed, JSON contract and unknown-field round trips, legacy `staffId` documents, amounts
(including Arabic-Indic digits), Arabic plural rules, expense/asset logic, and the SwiftData store
(dirty flags, deletes, pulls vs unpushed edits, unknown collections, low-stock → shopping, stock
check, mark paid).

## Not built yet (stubs or missing)

- Bills, subscriptions, budgets, staff cash, receipt QR (ZATCA) / photo reading, export: the models
  sync, there are no screens yet.
- Leave and staff calendar, staff daily tasks (incl. ticking a `stockCheck` task), clearance letter,
  problem reports, QR stickers, activity log: models only.
- Auto-correct (`autocorrect` function) is not called; `noteOriginal`/`descriptionOriginal` are shown
  when present.
- Invites: joining with a code works; creating an invite code isn't in the app yet.
- Push notifications / reminders, photos of people and assets (avatars use gradients and initials).
- No in-app language picker by design (system per-app language).

## Decisions made while building

- **No packages**: URLSession client instead of supabase-swift; SwiftData record rows instead of
  typed `@Model` classes, so any JSON round-trips unchanged.
- Sample data only in preview mode. When keys are set, the device store belongs to the signed-in
  household (wiped on sign-out or when another household signs in), so sample records never reach
  Supabase.
- Built-in expense categories have fixed ids (`cat-groceries`, `cat-utilities`, `cat-maintenance`,
  `cat-fuel`, `cat-household`, `cat-dining`, `cat-other`) so every device and the web agree.
- Older web builds stored staff documents with `staffId`; the app reads that as
  `ownerType: staff, ownerId` and keeps the old field when saving.
- Liquid Glass comes from system components (tab bar, toolbars, menus, sheets, buttons). Custom glass
  only on the floating *Mark paid* bar. Content cards are bordered, not glass. Primary actions use
  `.glassProminent` tinted with the accent and `onAccent` text (keeps Graphite readable in dark mode).
- App tint is the accent's `accentText` value (readable on the background); fills use `accent`.
- The profile hero uses the system back and edit buttons (glass circles in iOS 26) over the hero
  instead of custom round buttons, so swipe-back and iPad split view keep working.
- Amounts show up to 2 decimals (receipts have halalas); the web shows whole numbers.
- Staff logins only see their own properties and never see the Staff tab, prices or salaries.

## Unverified APIs

Written from memory of the iOS 26 SDK; check these first if the build fails:

- `Tab(_:systemImage:value:content:)` with a `String` title, and `if` inside `TabView { }` (hiding
  the Staff tab) — fallback: always add the tab and show a "Admins only" view.
- `.tabViewStyle(.sidebarAdaptable)`, `.tabBarMinimizeBehavior(.onScrollDown)`.
- `.buttonStyle(.glassProminent)` / `.buttonStyle(.glass)`.
- `GlassEffectContainer(spacing:content:)`, `.glassEffect(.regular, in: .rect(cornerRadius:))`.
- `ToolbarSpacer(.fixed, placement: .topBarTrailing)` (Home toolbar) — safe to delete.
- `.onScrollGeometryChange(for:of:action:)` with `contentOffset` / `contentInsets` (iOS 18).
- `.toolbarBackgroundVisibility(.hidden, for: .navigationBar)` (iOS 18).
- `@Entry` in `EnvironmentValues` (Xcode 16+).
- `ModelConfiguration(_:isStoredInMemoryOnly:cloudKitDatabase: .none)`.
- `VNDocumentCameraViewControllerDelegate` isolation under Swift 6 (the coordinator is left
  un-annotated so it inherits whatever VisionKit declares).
- `UIColor(dynamicProvider:)` closure being `@Sendable` in Swift 6 (used by `Color.dynamic`).
- `nonisolated(unsafe) static let` formatters in `Fmt`.
- `.quickLookPreview($url)`, `PhotosPickerItem.loadTransferable(type: Data.self)`.
- `LabeledContent { } label: { Text; Text }` (two-line labels).
- Some SF Symbol names: `air.conditioner.horizontal`, `house.lodge`, `figure.and.child.holdinghands`,
  `gauge.with.dots.needle.33percent`, `person.crop.rectangle.stack`, `drop.halffull`.
- XcodeGen putting `Localizable.xcstrings` in Copy Bundle Resources (XcodeGen 2.39+).
