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
| Logic | `HomeManager/Logic` | `Dates` and `Payroll` are line-by-line ports of `dates.ts` and `payroll.ts` (pure, string dates, integer day numbers, so no time-zone or Hijri-calendar surprises). `StaffExtras` (leave, calendar, tasks, clearance lines), `ExpenseRules` (budgets, duplicates, cash, bills, renewals, CSV), `Zatca` (receipt QR) and `Match` (`bestMatch`) port `staffExtras.ts`, `expenses.ts`, `zatca.ts` and `match.ts`; `Reminders` ports the `assets.ts` rules. `Seed` ports `seed.ts`; `SeedExtras` / `SeedMore` add the other sample data. |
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
- `homemanager://assets/<id>` opens that asset (the printed QR stickers).

**Home** — the same *Needs attention* cards and order as the web Home: unpaid salaries (from the
25th, and earlier months), iqama / passport / contract within 60 days, maintenance due within 14
days, bills due within a week, subscriptions renewing within 3 days, vehicle papers, oil change and
warranties within 30 days, staff expenses waiting for approval, new problem reports, low stock, and
leave overlaps. Horizontal cards on iPhone, a grid on iPad. *This month*: spending (with budgets at
risk), payroll, salaries paid, loans outstanding, who's on leave today. Quick actions: add expense,
scan receipt, report a problem, shopping. Staff logins get "Hello, {name}", their tasks for today,
their cash and their quick actions.

**Household staff**
- List with summary strip, alert badges, search, swipe to mark paid, context menu (pay, call).
- Profile: gradient hero under a transparent bar (title fades in on scroll), stat strip, a
  scrolling segment bar with **Pay / Raises / Loans / Benefits / Leave / Tasks / Papers**, floating
  Liquid Glass *Mark paid* bar, **+** menu for every sheet.
- Pay, Raises (Swift Charts step chart), Loans (progress, payback month), Benefits, Papers (iqama
  with Hijri date, passport, contract + extensions, documents with Quick Look, clearance letter,
  staff login).
- **Leave**: annual allowance left (allowance is now on the staff form), days taken this year by
  type, list; add-leave sheet with an overlap warning; **staff calendar** (month grid, Sunday first,
  a dot per person off, overlap days highlighted, the picked day's details, upcoming leave).
- **Tasks**: today's tasks with tick boxes and "Done by …"; a stock-check task opens the count screen
  and is ticked when the count finishes; add/edit task (daily, on certain days, once; stock check);
  More › Staff tasks lists everyone's.
- **Clearance letter** (مخالصة نهائية): starting lines from `defaultClearanceLines`, editable
  owed/deducted lines and totals, the legal note, the exact English and Arabic letter templates from
  `clearance.tsx` (fixed-language strings and dates whatever the app language), two signature pads
  (SVG path data on a 300×120 box, the web's format), save, and an A4 PDF (ImageRenderer) to share
  or print (`UIPrintInteractionController`).
- Sheets: mark paid, raise, loan, deduction, benefit, document (VisionKit scanner → PDF, Photos,
  Files), extend contract, add/edit staff, staff login, leave, task, clearance.

**Expenses** (Admins: Overview / Bills / Subscriptions / Staff cash / Stores; staff: My expenses)
- Overview: month switcher, spent with change vs last month, pending approvals, donut by category
  (optionally with staff salaries), **budget bars** (warning at 80%, over at 100%) and a budgets
  editor, top stores, by person, by property, last 6 months, recent, CSV export (with a byte-order
  mark for Arabic in Excel).
- **Bills**: due soon, bill accounts with the last amount and an unusual-bill flag, account detail
  with a 12-month chart (unusual months in red), add a month's bill, *Mark paid* creates a Utilities
  expense linked to the statement, add/edit/delete accounts.
- **Subscriptions**: monthly total, add/edit, *Renewed* logs the expense and moves the date on.
- **Staff cash**: balances (low under 150 SAR), history, give cash / record returned cash.
  Approving a staff-cash expense deducts it from the worker's float once; deleting it removes that.
- Expense form: amount, date, store (matched by name, alias or VAT number; new stores added on the
  spot), category, property, method, paid by (you or a worker), VAT, note, link to an asset or a
  project, **duplicate warning** (same QR, or same store + date + amount) with *Save anyway*.
- **Receipt scanning**: VisionKit `DataScannerViewController` for the QR, Vision barcode detection on
  a receipt photo, paste the QR text, or a sample receipt; `Zatca.decode` port; prefills the form and
  matches the store with `bestMatch` (`Match.shop`).

**Assets** — grouped by type plus wishlist, detail with warranty, vehicle papers, mileage, oil change
(by months or the km estimate, as in `assets.ts`), price, estimated value, total cost, fines,
maintenance, documents; add/edit; log mileage; **report a problem**; **QR sticker** (CoreImage
`CIQRCodeGenerator`, four per A4 page, print or share).

**More** — Maintenance with **Due / Repairs / Reports / History** (reports: *Create repair job*,
which marks a working asset "needs repair", or *Dismiss*), Service providers, Projects, Stock
(count screen, auto shopping list), Shopping list, Staff calendar, Staff tasks, **Activity log**
(the server's `activity` table with member names; "Nothing yet" without an account), Settings
(incl. **Invite an Admin**, which inserts into `household_invites` and shows the code to share).

**Tests** (`HomeManagerTests`, Swift Testing): dates, payroll, alerts, seed, JSON contract and
unknown-field round trips, amounts, Arabic plurals, expense/asset logic, the SwiftData store, plus
ZATCA (exact same base64 as the web, Arabic seller round trip, URL-safe input, long-form lengths),
name matching, leave/tasks/clearance, budgets, duplicates, unusual bills, renewals, CSV, signature
paths, deep links, and the store actions (cash deduction on approval, bill payment, renewal,
budgets, report → repair job, task ticks and stock-check completion). Expected values were produced
by running the web's `src/lib/*.ts` with Node.

## Not built yet

- Auto-correct (`autocorrect` function) isn't called; originals are shown when present.
- Problem-report photos, adding fines/accidents, "add spare part to shopping list", store detail
  pages with stats, "I'm going shopping" stock-check requests, and the web's "preview as staff"
  (iOS has staff sign-in in preview mode instead).
- Push notifications / reminders, photos of people and assets (avatars use gradients and initials).
- Monthly report as Excel/PDF (CSV export only).
- No in-app language picker by design (system per-app language).

## Decisions made while building

- **No packages**: URLSession client instead of supabase-swift; SwiftData record rows instead of
  typed `@Model` classes, so any JSON round-trips unchanged.
- Sample data only in preview mode. When keys are set, the device store belongs to the signed-in
  household (wiped on sign-out or when another household signs in), so sample records never reach
  Supabase. The iOS sample household mirrors the web seed (same staff, tasks, leave, bills,
  subscriptions, budgets, cash, reports).
- Built-in expense categories use the web's ids, names, Arabic names and icons
  (`BUILT_IN_CATEGORIES` in src/data/seed.ts).
- Older web builds stored staff documents with `staffId`; the app reads that as
  `ownerType: staff, ownerId` and keeps the old field when saving.
- Liquid Glass comes from system components (tab bar, toolbars, menus, sheets, buttons). Custom glass
  only on the floating *Mark paid* bar. Content cards are bordered, not glass. Primary actions use
  `.glassProminent` tinted with the accent and `onAccent` text (keeps Graphite readable in dark mode).
- The staff profile's 7 segments and the 5 expense segments use a scrolling segment bar (DESIGN.md
  › Category row) because a segmented control is too cramped on small iPhones.
- App tint is the accent's `accentText` value (readable on the background); fills use `accent`.
- The profile hero uses the system back and edit buttons (glass circles in iOS 26) over the hero.
- Amounts show up to 2 decimals (receipts have halalas); the web shows whole numbers.
- A yearly subscription renewing on 29 Feb moves to 28 Feb the next year (the web writes an invalid
  "29 Feb"). Asset reminders on Home use the web's 30-day window.
- The clearance letter's amounts the law decides (end-of-service award, leave pay) start at 0 for
  the Admin to fill in, as on the web; the legal note is shown above the lines.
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
- `DataScannerViewController(recognizedDataTypes: [.barcode(symbologies: [.qr])], …)`,
  `isSupported` / `isAvailable`, `startScanning()`, and the delegate's isolation under Swift 6.
- `VNDetectBarcodesRequest` / `VNImageRequestHandler` (could move to the newer Swift Vision API).
- `ImageRenderer.render { size, draw in … }` into a `CGContext` PDF; `UIPrintInteractionController`.
- `CIFilter.qrCodeGenerator()` (`CoreImage.CIFilterBuiltins`).
- `SectorMark(angle:innerRadius:angularInset:)` and `.chartBackground` (iOS 17 Charts).
- `.navigationDestination(item:)`, `.onOpenURL`, `Grid` / `GridRow`.
- `.highPriorityGesture(DragGesture(minimumDistance: 0))` on the signature pads inside a `Form`
  (should draw without scrolling the form).
- `DateFormatter.shortWeekdaySymbols` etc. are implicitly unwrapped (`?? []` used).
- Several buttons inside one `List` row use `.borderless` / `.glass` so each taps on its own.
