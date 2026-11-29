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

| Area | Status |
|---|---|
| Sign-in | Admin email + password, create account, password reset email, Staff username + PIN, set up or join a household, sample mode |
| Shell | `NavigationSuiteScaffold`: bottom bar on phones, navigation rail on medium widths, permanent drawer on expanded widths. Tabs: Home, Staff, Expenses, Assets, More. Staff logins get Shopping instead of Staff |
| Property switcher | Top-app-bar icon button with a dropdown (All + each property, check on the current one, "Add property" for Admins); hidden with one property. On Home, Staff, Expenses, Assets, Shopping (also Maintenance and Projects) |
| Home | Greeting, "Needs attention" cards (unpaid salaries from the 25th, iqama/passport/contract within 60 days, maintenance due within a week, low stock), this month's payroll, salaries paid, loans outstanding, spending this month |
| Household staff | List with payroll summary and alert badges, former staff. `ListDetailPaneScaffold` (list and profile side by side on tablets/foldables, predictive back on phones). Profile: hero, stat strip, tabs Pay / Raises (Canvas step chart) / Loans (progress) / Benefits / Papers (expiry badges, Hijri date under the iqama expiry, documents). Bottom "Mark paid" bar. Sheets: mark paid (with breakdown) or unpaid, add raise, loan, deduction, benefit, document (ML Kit document scanner, Photo Picker, PDF picker), extend contract. Add/edit staff |
| Settings (More) | Appearance (System/Light/Dark cards with mini previews, 8 accent swatches + Dynamic color on Android 12+, live preview), Language (per-app locale, full RTL), Properties + add property, sync status + "Sync now", reset sample data, sign out |
| Expenses | Grouped by month with category totals, add/edit by hand (store typed or picked, matched by name/alias or created; category, property, method, paid by, VAT, note), approve/reject staff expenses, delete, stores list + add/edit store |
| Assets | List by type with status and nearest-date badges, wishlist, detail (key dates: warranty, istimara, insurance, Fahas; specs; vehicle info, mileage, oil change; spare parts; papers; maintenance; total cost), add/edit with vehicle fields; prices kept apart in `asset_costs` |
| Maintenance | Due recurring jobs, open repairs, staff problem reports (make a repair job / dismiss), history; job detail with "Mark done" (logs it and moves the next due date), add/edit job |
| Service providers | List, detail (jobs, total spent, call), add/edit |
| Home projects | List with budget progress, detail (quotes with accept, linked expenses), add quote, add/edit project |
| Shopping and stock | Shopping list (add, tick, clear bought), stock levels with −/+, items at or below their low level go on the list automatically, "Add low items to the list", "Stock checked 2 hours ago by Lakshmi", quick stock count screen that records a `stock_checks` entry |
| Sync | `SyncService`: pull `records` with `updated_at > since` in pages of 1000, apply, push local changes as upserts (`deleted: true` for deletes); runs while the app is open, soon after each change and every minute |

### Not built yet (data is stored and synced, but there is no screen)

- Staff logins management (the `AuthService.createStaffLogin / resetStaffPin / removeStaffLogin` calls exist), inviting another Admin (only joining with a code is built).
- Leave and the staff calendar, staff daily tasks (including opening the stock count from a `stockCheck` task; use "Count stock now" in Shopping for now), the clearance letter.
- Bills, subscriptions, budgets and staff cash screens; expense charts beyond category totals; CSV export.
- Receipt scanning (ZATCA QR / OCR), auto-correct, photos of people and assets, asset document upload, QR stickers.
- Reminders / push notifications, activity log, staff problem-report form.
- Retrying a failed document upload (the file stays on the phone and the record has no `path`).

## Decisions made while building (owner was asleep)

- **Versions:** Kotlin 2.3.21, kotlinx.serialization 1.11.0, coroutines 1.10.2 and Ktor 3.4.3 match what
  supabase-kt 3.6.0 is built with (checked on Maven Central). AGP 8.13 with the classic
  `kotlin-android` plugin rather than AGP 9's built-in Kotlin, because its DSL is the one I am sure of.
- **Sample data** is a port of the web app's current `buildSeed()` (4 staff, Home + Farm, expenses,
  bills, assets, jobs, providers, projects, stock, one stock check), relative to today.
- **Unknown JSON fields are kept.** Every record is stored as raw JSON. Saving merges the new values over
  it: unknown keys stay (top level, nested objects, and list items with the same `id`); a known optional
  field that was cleared is removed. Records this version cannot read (for example a new enum value from a
  newer app) are kept, re-synced untouched and hidden from the screens (More shows a note).
- **Sync order** follows DATA_MODEL.md (pull, apply, push). A pulled row is skipped while the same record
  has an unpushed local change, so the local edit wins until it is pushed (last write wins).
- **Numbers:** whole amounts are written as `2500`, not `2500.0`. On screen, money shows up to two
  decimals (the web rounds to whole SAR). All digits are Latin; dates are Gregorian with Arabic month
  names in Arabic; the iqama Hijri date uses Umm al-Qura via ICU.
- **Documents** use `ownerType` / `ownerId` from types.ts; an old `staffId`-only document still shows.
  Files are copied to the app's private storage and, with Supabase, uploaded to
  `household-files/<household>/staff/<staffId>/<docId>-<file>`.
- **Dynamic color** is a 9th accent on Android 12+, saved on the phone only (`user_settings.accent` keeps
  the last design accent, so the web app is not sent a value it does not know).
- **Material 3 Expressive** components are not used: the stable Material 3 versions available when this
  was written may not include them, so standard Material 3 is used throughout.
- **Fonts:** the system font. To use Figtree and IBM Plex Sans Arabic, add the TTFs under `res/font` and
  set the `FontFamily` in `ui/theme/Theme.kt` (`AppTypography`).
- **Staff logins** see Home, Shopping, Expenses, Assets and More, never salaries, loans or papers.
- **Sync runs only while the app is open** (no background work yet).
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
  data/actions/    StaffActions, HouseActions (what the screens change)
  data/settings/   accent, mode, language, property filter, session
  logic/           Dates and Payroll (ports of src/lib), amounts, ids, staff-login rules, summaries
  sync/            Supabase client, SyncService, AuthService, SessionController, FileUploader
  platform/        Android-only: AtomicFile storage, per-app language, Hijri, pickers and scanner
  ui/theme/        DESIGN.md tokens → Material color schemes, typography, shapes
  ui/format/       money/date formatting, enum labels, expiry texts
  ui/components/   badges, rows, stat strip, gradient button, fields, sheets, property menu
  ui/navigation/   type-safe routes, NavigationSuiteScaffold shell, NavHost
  ui/<feature>/    signin, home, staff (+ sheets), expenses, assets, more, settings, shopping
app/src/test/      JUnit tests (plain JVM): dates, payroll, JSON contract, store, seed, sync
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
  kotlinx.serialization 1.11.0 and Ktor 3.4.3 artifacts, and **all 41 unit tests pass**.
- Everything under `ui/` except `navigation/AppNav.kt`, `AppNavHost.kt` and the nav-controller part of
  `AppShell.kt` **type-checks** against Compose Multiplatform 1.8.2 desktop artifacts (Material 3,
  adaptive 1.1.2, navigation suite, icons), with small stubs for `R`, `stringResource` and
  `collectAsStateWithLifecycle`.
- Not compiled: Navigation Compose wiring, `platform/`, `MainActivity`, `HomeManagerApp`,
  `AppContainer`, Gradle/AGP scripts and resources (checked by reading only).

Re-run with `tools/cloud-check/run.sh --cache` (needs `gradle`, JDK 21, Python 3; `--cache` adds a local
cache that retries the flaky Maven Central responses seen behind the cloud proxy).

## Versions

`gradle/libs.versions.toml`: AGP 8.13.0, Kotlin 2.3.21, compileSdk/targetSdk 36, minSdk 26,
Compose BOM 2025.10.00 (Material 3 1.4.0), material3-adaptive 1.1.0, Navigation 2.9.0,
activity-compose 1.10.1, appcompat 1.7.0, lifecycle 2.8.7, supabase-kt BOM 3.6.0, Ktor OkHttp 3.4.3,
ML Kit document scanner 16.0.0-beta1. Newer stable versions should work; bump them in the catalog.

## Unverified APIs

Could not be compiled against the real Android artifacts here. Most likely to need a tweak first:

1. **Library versions from memory** (Google Maven was blocked): AGP 8.13.0, Compose BOM 2025.10.00,
   core-ktx 1.16.0, activity-compose 1.10.1, appcompat 1.7.0, lifecycle 2.8.7, navigation 2.9.0,
   material3-adaptive 1.1.0, ML Kit document scanner 16.0.0-beta1, compileSdk 36.
2. **Navigation Compose type-safe routes** (`ui/navigation/AppNavHost.kt`, `AppNav.kt`, `AppShell.kt`):
   `navigation<Graph>(startDestination = Route)`, `composable<Route>`, `toRoute<T>()`,
   `NavDestination.hierarchy` / `hasRoute(KClass)`, `findStartDestination()`.
3. **`NavigableListDetailPaneScaffold`** (`ui/staff/StaffListDetail.kt`): the Android-only scaffold with
   predictive back; the rest of the adaptive 1.1 API used (`rememberListDetailPaneScaffoldNavigator`,
   suspend `navigateTo` / `navigateBack`, `currentDestination?.contentKey`, `AnimatedPane`) was
   type-checked through Compose Multiplatform.
4. **Material 3 1.4 deprecations** (warnings, not errors expected):
   `NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo` and
   `WindowSizeClass.windowWidthSizeClass` (window-core 1.4).
5. **ML Kit Document Scanner** (`platform/AndroidPlatform.kt`): `GmsDocumentScannerOptions`,
   `GmsDocumentScanning.getClient(...).getStartScanIntent(activity)`,
   `GmsDocumentScanningResult.fromActivityResultIntent(...).pdf`. Needs Google Play services.
6. **Hijri date** (`platform/HijriFormatter.kt`): `android.icu.text.SimpleDateFormat` with
   `ULocale("ar_SA@calendar=islamic-umalqura;numbers=latn")`; falls back to `java.time.chrono.HijrahDate`.
   Check the exact output text on a device.
7. **Per-app language** below Android 13: `AppCompatDelegate.setApplicationLocales` with
   `AppLocalesMetadataHolderService` (`autoStoreLocales`) and an `AppCompatActivity`.
8. **System bars**: `enableEdgeToEdge(SystemBarStyle.auto(...) { dark })` from Compose
   (`MainActivity.kt`).
9. **Photo Picker / file picker**: `ActivityResultContracts.PickVisualMedia`, `OpenDocument`,
   `PickVisualMediaRequest(...)`; `FileProvider` (`res/xml/file_paths.xml`).
10. **Supabase at runtime**: compiled against 3.6.0, but never run against a live project:
    `rpc(...).decodeAs<String>()` for the uuid results, `upsert { onConflict = … }`, RLS for staff logins,
    and the `staff-login` function's response.
11. **Release build**: R8 rules in `app/proguard-rules.pro` for kotlinx.serialization and Ktor are
    a starting point; try a release build before shipping.
