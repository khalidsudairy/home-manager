# Home Manager for Android

Native Android app for Home Manager, written in Kotlin with Jetpack Compose and Material 3. It shares the
data contract with the web app (`docs/DATA_MODEL.md`, `src/data/types.ts`) and works offline on sample
data until Supabase keys are added.

> **Build status:** this project was written in a cloud container that could not reach Google Maven,
> so **it has not been built with the Android Gradle Plugin yet**. What *was* compiled and tested is
> listed under [Verification](#verification). Expect to fix a few small things on the first build in
> Android Studio; the likely spots are listed under [Unverified APIs](#unverified-apis).

## Open and run

1. Install a recent Android Studio (it bundles JDK 17+ and the Android SDK).
2. **File › Open** and pick this folder, `native/android`. Let Gradle sync.
   The Gradle wrapper (8.14.3, jar included) downloads Gradle itself. If the wrapper jar is ever
   missing, run `gradle wrapper --gradle-version 8.14.3` here, or let Android Studio set it up.
3. Pick a phone, foldable or tablet emulator and press **Run**.

From a terminal: `./gradlew :app:installDebug` (app) and `./gradlew :app:testDebugUnitTest` (unit tests).

If Android Studio offers to upgrade the Android Gradle Plugin (for example to AGP 9 with built-in Kotlin)
or the SDK level, it is safe to accept. See [Versions](#versions).

## Supabase keys

The app reads two values from `local.properties` (never committed; see `local.properties.example`):

```properties
SUPABASE_URL=https://your-project-ref.supabase.co
SUPABASE_ANON_KEY=your-anon-key
```

Rebuild after changing them. They end up in `BuildConfig.SUPABASE_URL` / `BuildConfig.SUPABASE_ANON_KEY`.

- **Without keys:** any email and password open the sample household, stored only on the phone
  (same as the web preview).
- **With keys:** Admins sign in with email and password, or create an account and then a household
  (`rpc create_household`) or join one with an invite code (`rpc accept_invite`). Staff sign in with
  username and 6-digit PIN (email `<username>@staff.home-manager.invalid`). "Try it with sample data"
  is still offered. Sample data is never uploaded: signing in starts an empty household and pulls it.

## What is in the app

Every feature of the web app (`src/app`) is built. The web screens were ported one by one; the store
rules behind them (`src/data/store.ts`, `src/lib/*.ts`) live in `data/actions` and `logic`.

| Area | What it does |
|---|---|
| Sign-in | Admin email + password, create account, password reset email, Staff username + PIN, set up or join a household, sample mode |
| Shell | `NavigationSuiteScaffold`: bottom bar on phones, navigation rail on medium widths, permanent drawer on expanded widths. Tabs: Home, Staff, Expenses, Assets, More; staff logins get Shopping instead of Staff. "Previewing as …" banner while an Admin previews as staff |
| Property switcher | Top-app-bar icon button with a dropdown (All + each property, check on the current one, "Add property" for Admins); hidden with one property |
| Home | "Needs attention" cards in the web's order (`logic/Attention.kt`: people and pay, then cars, bills and maintenance, then the rest; soonest first): unpaid salaries (one card per person: "November salary · amount", or "3 months unpaid · total"), iqama/passport/contract, maintenance, bills due within a week, subscriptions renewing, car papers/oil/warranties, pending expenses, problem reports, low stock, leave overlaps. This month (spending with budgets at risk, payroll, salaries paid, loans, on leave today) and quick actions. Staff home: today's tasks, my cash, quick actions, upcoming leave |
| Household staff | List and profile side by side on tablets (`ListDetailPaneScaffold`). Profile photo (hero and list); the nationality shows as the country in the app's language ("Philippines" / "الفلبين"). Tabs Pay / Raises / Loans / Benefits / **Leave** (allowance left, days taken by type) / **Tasks** / Papers (expiry badges, Hijri date under the iqama, clearance letter, staff login, documents that open in the viewer). Add/edit staff with photo (pick or take), leave allowance and "Salary paid up to" (a month stepper; months up to it count as paid and show "Paid before using the app" in the pay history). The staff list shows one unpaid badge per person ("3 months unpaid" or "Nov · Unpaid") |
| Leave and calendar | Add leave with the number of days and a warning when it overlaps someone else's; month calendar (Sunday first) with who is off, clashes highlighted, upcoming leave |
| Staff tasks | Daily, on certain weekdays, or once; all staff's tasks today; a stock-check task opens the count and ticks itself when the count is finished |
| Clearance letter | English and Arabic side by side (the web's wording; "of Filipino nationality" / "الجنسية الفلبينية" from `logic/Nationalities.kt`; the Arabic text uses the household's Arabic name), editable owed/deducted lines (suggested: unpaid salary and loans left only; legal amounts are for the Admin to add, with the legal note), two signature pads stored as the web's SVG path data, print or save as PDF through the system print dialog |
| Staff logins, invites | Create, reset PIN or remove a staff login (`staff-login` function); invite another Admin (one-time code) |
| Household names | Settings › Account and sync: the household name and "Household name in Arabic" (Admins, or anyone in sample mode). Saved to `households.name` / `name_ar` for a connected Admin, then kept on the phone; both are loaded at sign-in. In Arabic the app shows the Arabic name wherever the household name appears |
| Expenses | Overview (month picker, total vs last month, donut by category with "include salaries", budgets, top stores, by person, by property, last 6 months bars, recent, CSV export via the share sheet), Bills (due, all bills, unusual-bill flag), Subscriptions (monthly total), Staff cash, Stores. Staff see "My expenses" and their cash |
| Expense form | Store picker (as you type, other spellings, closest match, add new store), category, property, method, paid by, note (auto-corrected), VAT, link to an asset or project, duplicate warning with "Save anyway". Expense page with approve/reject (an approved staff-cash purchase comes out of their cash once), edit, delete |
| Receipt scanning | ZATCA e-invoice QR with the camera (Google code scanner) or from a photo of the receipt (ML Kit), or pasted text; "Try an example". The store is matched by VAT number, then by name |
| Bills, subscriptions, budgets, cash, stores | Bill page with a 12-month chart (unusual months in red), add a month, Mark paid creates the expense. Subscription form with "Renewed" (logs the expense, moves the date). Budgets per category. Give/return cash and history. Store page: name, icon, color, default category, VAT number, other spellings |
| Assets | Two-column grid with cover photos and date badges, filter by type, wishlist. Asset page: swipeable photo hero with "1 / N", value now and total cost of ownership, report a problem, Photos (add, take, make cover, remove), key dates, vehicle (mileage reading, oil done, fines and accidents), smart-device info, spare parts with "Add to shopping list", maintenance, linked expenses, documents (photo or PDF), QR sticker (print four) |
| Maintenance | Due / Repairs / Reports (with the photo; tap to open it full size; make a repair job or dismiss) / History. Job page: Mark done with cost, optionally added as an expense; edit; delete. Add/edit job (prefilled from an asset) |
| Problem reports | Staff and Admins, with an optional photo and auto-corrected text |
| Shopping and stock | Stock-check line ("Stock checked 2 hours ago by Lakshmi", or stale), "I'm going shopping" (asks the right person for a stock check today), Count stock, add with auto-correct ("already on the list", "matched …"), tick/clear bought, stock −/+, low items go on the list, add/edit stock items. Staff see only their properties |
| Files | `household-files/<householdId>/<folder>/<name>` with 1-hour signed URLs (cached); in sample mode files up to 2 MB stay on the phone as a `data:` URL and are never pushed |
| Reminders | The owner's phone schedule (docs/FEATURES.md › Reminders and notifications, same as iPhone): at 9:00, Admins only, off until turned on in More › "Remind me on this device" (asks for the notification permission). One notification lists what reaches a reminder day (`logic/Reminders.kt`), in the app's language |
| Activity log | Who changed what and when (last 300, on this device) |
| Deep links | `homemanager://assets/<id>` (the QR stickers) opens the asset |
| Sync | `SyncService`: pull `records` newer than the saved cursor in pages of 1000 (a page that ends inside a group of rows with the same `updated_at` continues with `>=` and an offset; docs/DATA_MODEL.md › Sync), apply, push local changes as upserts (`deleted: true` for deletes); runs while the app is open |

## Decisions made while building (owner was asleep)

- **Versions:** Kotlin 2.3.21, kotlinx.serialization 1.11.0, coroutines 1.10.2 and Ktor 3.4.3 match what
  supabase-kt 3.6.0 is built with (checked on Maven Central). AGP 8.13 with the classic
  `kotlin-android` plugin rather than AGP 9's built-in Kotlin, because its DSL is the one I am sure of.
- **Sample data** is a port of the web app's `buildSeed()` (4 staff, Home + Farm, expenses, bills,
  assets, jobs, providers, projects, stock, one stock check), relative to today. The parity test checks
  it field for field against the web's own seed.
- **Unknown JSON fields are kept.** Every record is stored as raw JSON. Saving merges the new values over
  it: unknown keys stay (top level, nested objects, and list items with the same `id`); a known optional
  field that was cleared is removed. Records this version cannot read (for example a new enum value from a
  newer app) are kept, re-synced untouched and hidden from the screens (More shows a note).
- **Sync order** follows DATA_MODEL.md (pull, apply, push). A pulled row is skipped while the same record
  has an unpushed local change, so the local edit wins until it is pushed (last write wins).
- **Numbers and dates:** whole amounts are written as `2500`, not `2500.0`; timestamps like JavaScript's
  `toISOString()` (`…T10:00:00.000Z`). On screen all digits are Latin; dates are Gregorian with Arabic
  month names in Arabic; the iqama Hijri date uses Umm al-Qura via ICU.
- **Documents** use `ownerType` / `ownerId` from types.ts; an old `staffId`-only document still shows.
  Files are saved like the web (`src/sync/files.ts`): `staff/<id>/<docId>-<file>`, `assets/<id>/…`
  (asset photos `assets/<id>/<photoId>.jpg`), profile photos `staff/<id>/photo-<time>.jpg`. Photos are
  shrunk to 1600 px JPEG (quality 0.78) and turned upright. If an upload fails, nothing is saved and the
  web's message is shown.
- **Problem-report photos** use `ProblemReport.photo` (same as the web and iOS), stored at
  `<householdId>/receipts/<userId>/report-<reportId>.jpg`, because the storage rules only let staff
  upload under `receipts/<their id>/`. Admins see a thumbnail in Maintenance › Reports and tap it to open
  the full photo.
- **Receipt store match:** a receipt's store is picked by VAT number, then by the closest name (the web
  only suggests the name match; here it is pre-selected and can be changed).
- **Reminder days** (`logic/Reminders.kt`) follow the owner's schedule in FEATURES.md exactly, the
  same days as the iOS planner: iqama and contract end 60/30/7 days before; passport 90/60/30; car
  papers and oil change 30/7 and on the day; warranty end 30/7; maintenance 14 and on the day; bills 7
  and on the day; subscriptions 3 and on the day; unpaid salary on the 25th, then the 1st of the next
  month. Anything overdue is reminded weekly at 9:00 on the missed date's weekday, from 7 days after it,
  until handled; an unpaid salary counts from the 1st of the next month (October's: 8, 15, 22 Nov …);
  an ended warranty gets no weekly reminder. Staff logins get no phone reminders. The setting is
  `remindersEnabled` (off by default), like `Preferences.remindersEnabled` on iOS.
- **Nationalities** (`logic/Nationalities.kt`, a port of `src/lib/nationalities.ts`): the same 46
  countries and matching rules (English or Arabic, other spellings, with or without "ال", any alef,
  no diacritics). Anything not in the list stays as typed.
- **Household name in Arabic:** the letter's Arabic text uses `name_ar`, then the English name, then
  "منزلنا"; the English text uses the name or "Our Home".
- **Clearance letter:** the text is the web's, word for word, in both languages. The app suggests only
  unpaid salary and loans left; end-of-service and leave amounts are left for the Admin to enter (the
  app works out no legal amounts). Signatures are drawn left to right in both languages.
- **Dynamic color** is a 9th accent on Android 12+, saved on the phone only (`user_settings.accent` keeps
  the last design accent, so the web app is not sent a value it does not know).
- **Material 3 Expressive** components are not used: standard Material 3 throughout.
- **Fonts:** the system font. To use Figtree and IBM Plex Sans Arabic, add the TTFs under `res/font` and
  set the `FontFamily` in `ui/theme/Theme.kt` (`AppTypography`).
- **Staff logins** see Home, Shopping, Expenses, Assets and More, never salaries, loans or papers, and only
  the properties they work at.
- **Sync runs only while the app is open.** The only background work is the 9:00 reminder check, which
  reads the data on the phone and sends nothing anywhere.
- **Leave** can be added but not edited or deleted, as on the web.
- **New household:** after `create_household`, the default property (`prop-home`, name "", kind home,
  as on the web) and the built-in categories are saved as local changes and pushed at once, so other
  Admins and devices get them (staff point at `prop-home` as their main property).
- **Salary paid up to** (`Staff.paidThrough`, "YYYY-MM"): ported from `src/lib/payroll.ts`
  (`paidBeforeApp`, `isMonthPaid`, `groupSalaryAlerts`). Every unpaid-month check uses `isMonthPaid`:
  Home alerts and the "Salaries paid" count, the staff list, the profile's "Mark paid" bar, the
  clearance letter's suggested lines and the salary reminders. On the form it defaults to last month
  for a worker who started before this month, follows the start date until changed, keeps the saved
  value when editing, and is saved only if at or after the start month.
- **Built-in categories** use the same fixed ids as the web app (`cat-groceries` …), so two devices
  adding them write the same records.

## Project layout

```
app/src/main/java/app/homemanager/
  HomeManagerApp.kt, MainActivity.kt, AppContainer.kt   app start, edge-to-edge, wiring
  data/model/      data classes for every collection in types.ts
  data/json/       JSON settings and the unknown-field merge
  data/store/      HouseholdStore (StateFlow, local file, pending changes), collections registry
  data/seed/       sample household and built-in categories
  data/actions/    StaffActions, HouseActions, ExpenseActions (what the screens change)
  data/settings/   accent, mode, language, property filter, session
  logic/           ports of src/lib: Dates, Payroll, Spending (expenses.ts), Zatca, NameMatch (match.ts),
                   AssetMath (assets.ts), StaffExtras, Nationalities; plus Attention (Home cards), Reminders,
                   StockRules, QrCodes (ZXing), amounts, ids, staff-login rules
  sync/            Supabase client, SyncService, AuthService, SessionController, FileUploader,
                   FileStore (uploads / data URLs / signed URLs), Autocorrect (`autocorrect` function)
  platform/        Android-only: AtomicFile storage, per-app language, Hijri, photo/file/camera
                   pickers, document scanner, QR scanners, printing, sharing, ReminderWorker
  ui/theme/        DESIGN.md tokens → Material color schemes, typography, shapes
  ui/format/       money/date formatting, enum labels, expiry texts
  ui/components/   badges, rows, stat strip, buttons, fields, sheets, property menu, charts (donut,
                   bars), stored images (Coil), signature pad, attach file
  ui/navigation/   type-safe routes, NavigationSuiteScaffold shell, NavHost
  ui/<feature>/    signin, home, staff, expenses, assets, documents, more, settings, shopping
app/src/test/      JUnit tests (plain JVM): dates, payroll, JSON contract, store, seed, sync, actions,
                   web parity (resources/web-expected.json)
tools/web-expected/                               runs the web TypeScript with Node for the parity test
app/src/main/res/  strings (en + ar, generated), themes, adaptive icon, locales_config
tools/gen_strings.py, tools/android_strings.py   strings.xml generator
tools/cloud-check/                                 checks that work without Google Maven
```

### Strings

`res/values/strings.xml` and `res/values-ar/strings.xml` are generated from the web app's
`src/i18n/strings.ts` and `strings-more.ts`, plus `tools/android_strings.py` for Android-only text.
Run `python3 tools/gen_strings.py` from this folder after changing any of them. `{name}` placeholders
become positional `%N$s` (printed by the script); numbers are passed in already formatted, so Arabic
never shows Arabic-Indic digits. Keys ending in `_one … _other` become `<plurals>`.

## Verification

Done in the cloud container (no Android SDK):

- `data/`, `logic/` and `sync/` compile on the JVM against the real supabase-kt 3.6.0,
  kotlinx.serialization 1.11.0 and Ktor 3.4.3 artifacts, and **all 78 unit tests pass**.
- **Web parity:** `WebParityTest` compares the Kotlin ports with values produced by running the web
  app's own TypeScript (`src/lib/expenses.ts`, `zatca.ts`, `match.ts`, `assets.ts`, `staffExtras.ts`,
  `nationalities.ts`, `payroll.ts` (including "Salary paid up to" and grouped unpaid months),
  `dates.ts`, the sample data and the Home card order) under Node:
  `TZ=UTC node tools/web-expected/generate.mjs` writes `app/src/test/resources/web-expected.json`.
- Everything under `ui/`, including `AppNavHost.kt` (against small Navigation stubs, so every screen is
  called with the right argument types) and the scaffold part of `AppShell.kt`, **type-checks** against
  Compose Multiplatform 1.8.2 desktop artifacts (Material 3, adaptive 1.1.2, navigation suite, icons,
  Coil 3.3.0), with small stubs for `R`, `stringResource` and `collectAsStateWithLifecycle`.
- Every `R.string` / `R.plurals` key used in Kotlin exists in both languages.
- Not compiled: `platform/` (pickers, scanners, printing, ReminderWorker), `MainActivity`,
  `HomeManagerApp`, `AppContainer`, `AppNav.kt`, Gradle/AGP scripts and resources (checked by reading).

Re-run with `tools/cloud-check/run.sh --cache` (needs `gradle`, JDK 21, Python 3; `--cache` adds a local
cache that retries the flaky Maven Central responses seen behind the cloud proxy).

## Versions

`gradle/libs.versions.toml`: AGP 8.13.0, Kotlin 2.3.21, compileSdk/targetSdk 36, minSdk 26,
Compose BOM 2025.10.00 (Material 3 1.4.0), material3-adaptive 1.1.0, Navigation 2.9.0,
activity-compose 1.10.1, appcompat 1.7.0, lifecycle 2.8.7, supabase-kt BOM 3.6.0, Ktor OkHttp 3.4.3,
ML Kit document scanner 16.0.0-beta1, Google code scanner 16.1.0, ML Kit barcode-scanning 17.3.0,
ZXing core 3.5.3, Coil 3.3.0, WorkManager 2.10.1. Newer stable versions should work; bump them in the catalog.

## Unverified APIs

Could not be compiled against the real Android artifacts here. Most likely to need a tweak first:

1. **Library versions from memory** (Google Maven was blocked): AGP 8.13.0, Compose BOM 2025.10.00,
   core-ktx 1.16.0, activity-compose 1.10.1, appcompat 1.7.0, lifecycle 2.8.7, navigation 2.9.0,
   material3-adaptive 1.1.0, ML Kit document scanner 16.0.0-beta1, play-services-code-scanner 16.1.0,
   ML Kit barcode-scanning 17.3.0, work-runtime-ktx 2.10.1, compileSdk 36.
2. **Navigation Compose** (`ui/navigation/AppNav.kt`, `AppShell.kt`): `findStartDestination()`,
   `NavDestination.hierarchy` / `hasRoute(KClass)`, `popBackStack` + `navigate` for "replace".
   `AppNavHost.kt` was checked against stubs with the 2.9 shapes (`navigation<Graph>`, `composable<Route>`,
   `toRoute<T>()`).
3. **`NavigableListDetailPaneScaffold`** (`ui/staff/StaffListDetail.kt`): the Android-only scaffold with
   predictive back.
4. **Material 3 1.4 deprecations** (warnings, not errors expected):
   `NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo`, `WindowSizeClass.windowWidthSizeClass`.
5. **Pickers and camera** (`platform/AndroidPlatform.kt`, `MediaFiles.kt`): `PickVisualMedia`,
   `PickMultipleVisualMedia(10)`, `TakePicture` into a `FileProvider` cache file, `OpenDocument`,
   `android.media.ExifInterface(InputStream)` for rotation, `res/xml/file_paths.xml`.
6. **ML Kit**: Document Scanner (`GmsDocumentScanning…getStartScanIntent`,
   `GmsDocumentScanningResult.fromActivityResultIntent(...).pdf`), Google code scanner
   (`GmsBarcodeScanning.getClient(context, options).startScan()`), barcode scanning on a photo
   (`InputImage.fromFilePath`, `BarcodeScanning.getClient(options).process`). Need Google Play services.
7. **Printing**: an off-screen `WebView` + `PrintManager.print(createPrintDocumentAdapter(...))` for the
   clearance letter and QR stickers. The SVG signatures and QR codes should print; check on a device.
8. **Reminders**: a one-time `OneTimeWorkRequestBuilder<ReminderWorker>` with `setInitialDelay` to the
   next 9:00, each run queueing the next (`enqueueUniqueWork`, `KEEP` / `APPEND_OR_REPLACE`); Doze
   can delay a run a little. `Settings.ACTION_APP_NOTIFICATION_SETTINGS`,
   `NotificationCompat` with a channel, `POST_NOTIFICATIONS`; the small icon is the launcher
   foreground for now.
9. **Coil 3** (`ui/components/Images.kt`): `AsyncImage` with a `ByteArray` (sample-mode data URL) or a
   signed URL through `coil-network-okhttp`.
10. **Hijri date** (`platform/HijriFormatter.kt`): `android.icu.text.SimpleDateFormat` with
   `ULocale("ar_SA@calendar=islamic-umalqura;numbers=latn")`; falls back to `java.time.chrono.HijrahDate`.
11. **Per-app language** below Android 13: `AppCompatDelegate.setApplicationLocales` with
   `AppLocalesMetadataHolderService` (`autoStoreLocales`). Notifications and the bilingual letter use
   `createConfigurationContext` for the language they need.
12. **Supabase at runtime**: compiled against 3.6.0, but never run against a live project: storage
   upload/`createSignedUrl`/download, `functions.invoke("staff-login" | "autocorrect")`,
   reading and updating `households.name_ar`,
   `rpc(...).decodeAs<String>()`, `upsert { onConflict = … }`, RLS for staff logins.
13. **Release build**: R8 rules in `app/proguard-rules.pro` for kotlinx.serialization and Ktor are
    a starting point; try a release build before shipping.
