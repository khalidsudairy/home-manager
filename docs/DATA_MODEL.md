# Data model and sync contract

This is the contract shared by the web app (`src/`), the iOS app (`native/ios/`) and the Android app (`native/android/`). If you change it, change all three.

- **Canonical types:** [`src/data/types.ts`](../src/data/types.ts). Every object type there is stored as JSON.
- **Database:** [`supabase/migrations/`](../supabase/migrations/).
- **Server functions:** [`supabase/functions/`](../supabase/functions/).

## Conventions

- JSON field names are camelCase, exactly as in `types.ts`.
- Dates are `"YYYY-MM-DD"` strings, months are `"YYYY-MM"`, and timestamps are ISO 8601.
- Money is a number in SAR, with no currency field.
- IDs are client-generated strings, unique within a collection. Use something like `<prefix>-<time36>-<random6>`.
- Optional fields may be missing. Readers must not require them.
- Unknown fields must be kept when an object is edited and saved, so an older app doesn't wipe a field a newer app added.

## Tables

| Table | What it holds |
|---|---|
| `households` | One row per family: `id`, `name`, `name_ar` (optional Arabic name) |
| `household_members` | Who belongs to a household: `role` (`admin` or `staff`), `display_name`, plus `staff_id` (the `staff` record) and `property_ids` for staff. One login belongs to one household (`unique(user_id)`). |
| `household_invites` | Invite codes for adding another Admin (for example a spouse) |
| `user_settings` | Per-login appearance: `accent`, `mode` (`system`/`light`/`dark`), `lang` (`en`/`ar`) |
| `records` | All app objects: `(household_id, collection, id)` primary key, `data jsonb`, `created_by`, `updated_at`, `deleted` |
| `activity` | Server-written log of every add, change and delete (Admins only) |

## Collections in `records`

| `collection` | Type in `types.ts` | Admin | Staff |
|---|---|---|---|
| `properties` | `Property` | read/write | read |
| `staff` | `Staff` | read/write | — (`paidThrough?: "YYYY-MM"`: salary paid outside the app up to and including that month; those months count as paid) |
| `salary_payments` | `SalaryPayment` | read/write | — |
| `deductions` | `Deduction` | read/write | — |
| `loans` | `Loan` | read/write | — |
| `benefits` | `Benefit` | read/write | — |
| `documents` | `StaffDocument` (`ownerType`: staff, asset, property or project) | read/write | — |
| `leaves` | `Leave` | read/write | — |
| `clearances` | `Clearance` | read/write | — |
| `staff_tasks` | `StaffTask` | read/write | read tasks assigned to them |
| `task_completions` | `TaskCompletion` | read/write | add; read their own |
| `categories` | `Category` | read/write | read |
| `stores` | `Store` | read/write | read |
| `expenses` | `Expense` | read/write | add with `status: "pending"`; read their own |
| `bills` | `Bill` | read/write | — |
| `bill_statements` | `BillStatement` | read/write | — |
| `subscriptions` | `Subscription` | read/write | — |
| `budgets` | `Budget` | read/write | — |
| `cash_transactions` | `CashTransaction` | read/write | read their own float |
| `assets` | `Asset` | read/write | read at their properties |
| `asset_costs` | `AssetCost` (prices, kept apart from `assets`) | read/write | — |
| `vehicle_events` | `VehicleEvent` | read/write | — |
| `maintenance_jobs` | `MaintenanceJob` | read/write | — |
| `maintenance_logs` | `MaintenanceLog` | read/write | — |
| `problem_reports` | `ProblemReport` | read/write | add at their properties; read their own. Optional `photo` is stored under `receipts/<userId>/` |
| `providers` | `Provider` | read/write | — |
| `projects` | `Project` | read/write | — |
| `inventory_items` | `InventoryItem` | read/write | read/add at their properties |
| `shopping_items` | `ShoppingItem` | read/write | read/add at their properties |
| `stock_checks` | `StockCheck` | read/write | read/add at their properties |

The web app's state keys map to these names in `COLLECTIONS` in `types.ts`. For example, the state key `payments` is the collection `salary_payments`.

## Sync

Every client works offline first and syncs in the background.

1. **Pull:** `select collection, id, data, deleted, updated_at from records where household_id = $1 and updated_at > $since order by updated_at limit 1000`. Repeat until fewer than 1000 rows come back. Remember the largest `updated_at` seen as the next `$since`.
   - The server stamps `updated_at` with `now()`, the time of the whole push, so many rows can share one value. A full page can end partway through such a group, and `updated_at > last` would then skip the rest of it. To avoid that, order by `updated_at, collection, id`. After a full page, continue with `updated_at >= last` and an `offset` past the rows already read at `last`. Save `$since` only when the pull has finished. The iOS app does this (`SyncService.pull`); the web and Android apps still use the simple form.
2. **Apply:** for each row, replace the local object with `data`, or remove it locally if `deleted` is true.
3. **Push:** for each local change since the last push, upsert `{household_id, collection, id, data, deleted}` with conflict target `(household_id, collection, id)`. A delete is pushed as `deleted: true` with the last known `data`.
4. **Conflicts:** the last write wins. The server stamps `updated_at`.

Row-level security enforces the table above, so a staff login can only pull what it may see.

## Sign-in

- **Admins:** Supabase email and password. After the first sign-in, call `rpc('create_household', {household_name, admin_name})`. To join an existing household, call `rpc('accept_invite', {invite_code, member_name})`.
- **Staff:** an Admin calls the `staff-login` function with `{action: "create", staffId, username, pin, propertyIds}`. Staff then sign in with email `<username>@staff.home-manager.invalid` and their 6-digit PIN as the password, and the app builds that email from the username. The `.invalid` domain is reserved, so no email is ever sent to it.

## Files

- **Bucket:** private `household-files`.
- **Paths:**
  - `<household_id>/staff/<staffId>/<file>` (Admins)
  - `<household_id>/assets/<assetId>/<file>` (Admins)
  - `<household_id>/receipts/<userId>/<file>` (the uploader and Admins)

  Store the path in `StaffDocument.path`, `Expense.receipt.path`, `Staff.photo.path` or `Asset.photos[].path`.
- **Photos:** JPEGs are resized to at most 1600 px on the long side.
  - Staff photo: `<household_id>/staff/<staffId>/photo-<id>.jpg`
  - Asset photos: `<household_id>/assets/<assetId>/<photoId>.jpg`. The first photo in `Asset.photos` is the cover.
- **Documents:** photos or PDFs go at `<household_id>/staff/<staffId>/<docId>-<file name>` or `<household_id>/assets/<assetId>/<docId>-<file name>`.
- **`dataUrl`** is only used in sample-data mode and must never be pushed to the server. Show stored files through short-lived signed URLs.

## Server functions

| Function | Request | Response |
|---|---|---|
| `staff-login` | `{action: "create" \| "reset_pin" \| "remove", staffId, username?, pin?, propertyIds?}` (Admin only) | `{userId, username}` or `{ok: true}` |
| `autocorrect` | `{text, lang?: "en" \| "ar", known?: string[]}` | `{text, matched?: string, changed: boolean}` |

`autocorrect` returns the text unchanged when no Anthropic API key is set.
