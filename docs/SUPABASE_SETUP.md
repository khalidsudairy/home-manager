# Connect your Supabase account

The app works on sample data until you do this. It takes about 10 minutes and you only do it once.

## Status (30 Nov 2026)

Steps 1 and 3 are done:
- **Project:** `home-manager` on the free plan, in South Asia (Mumbai), the closest region to Saudi Arabia. Supabase has no Middle East region.
- **Project URL:** `https://epirniouufbmbkgvcent.supabase.co`
- **Database:** the migration ran. 6 tables, all with row-level security, and the private `household-files` bucket.
- **Server functions:** `staff-login` and `autocorrect` are deployed.
- **Checked with no one signed in:** reads come back empty, writes are refused, both functions answer "Not signed in", and storage lists nothing.

- **Confirm email is off** (owner's decision, 30 Nov 2026), so family can sign in straight away.
- **Tested live with the web app** (30 Nov 2026), then all test data was deleted:
  - sign-up, creating a household, adding a property and a staff member, syncing
  - an Admin creating a staff login, and that staff member signing in with username and PIN. They see the staff screens only, with no salaries.
  - a staff member sending a problem report with a photo. The record synced and the photo was stored at `<household>/receipts/<user>/`.
  - This found and fixed one bug: a new household's default property was never sent to the server.

Still to do:
- **Site URL** is still `http://localhost:3000`. It is only used in password-reset emails. Set it once the web app is online.
- Step 4 for the phone apps: put the keys in their git-ignored files (`native/ios/Config.local.xcconfig`, `native/android/local.properties`).
- Step 5: put the web app online.

## 1. Create the database

1. Open your Supabase project, or create one in the region closest to you (Supabase has no Middle East region; Mumbai or Frankfurt are closest).
2. Go to **SQL Editor › New query**.
3. Paste all of [`supabase/migrations/20261129000000_init.sql`](../supabase/migrations/20261129000000_init.sql) and press **Run**. This creates:
   - the tables: households, members, invites, settings, records and activity
   - the security rules, so each household only sees its own data and staff only see what's theirs
   - the private file bucket.

If you use the Supabase CLI instead, run `supabase link --project-ref <your-ref>` and then `supabase db push`.

## 2. Sign-in settings

Go to **Authentication › Providers › Email** and keep Email enabled.

**Confirm email** is optional:
- **On:** new Admins must click a link in their email before they can sign in.
- **Off:** family can start straight away.

Staff logins are created by the app (step 3), so they never get an email.

## 3. Server functions

From a computer with the [Supabase CLI](https://supabase.com/docs/guides/cli), run:

```bash
supabase functions deploy staff-login
```

```bash
supabase functions deploy autocorrect
```

When you have an Anthropic API key, add it as a secret and auto-correct switches on:

```bash
supabase secrets set ANTHROPIC_API_KEY=your-key
```

## 4. Point the apps at your project

Go to **Project Settings › API** and copy the **Project URL** and the **anon public** key. The anon key is meant to be in apps, because the security rules protect the data. **Never** put the `service_role` key in an app.

| App | Where the keys go |
|---|---|
| Web (Expo) | Copy `.env.example` to `.env.local` and fill in `EXPO_PUBLIC_SUPABASE_URL` and `EXPO_PUBLIC_SUPABASE_ANON_KEY` |
| iPhone / iPad | `native/ios`. See its README (`Config.xcconfig`) |
| Android | `native/android/local.properties`. See its README |

## 5. Put the web app online (optional)

1. Run `npx expo export -p web`. It writes a static site to `dist/`.
2. On Vercel, import the GitHub repo. `vercel.json` already sends every address to the app.
3. Add the two `EXPO_PUBLIC_…` variables in the Vercel project settings.

## How it fits together

- Every record is stored as JSON in one `records` table and synced both ways. See [DATA_MODEL.md](DATA_MODEL.md).
- Offline changes are kept and pushed when the connection returns. When two people edit the same record, the last edit wins.
- The server's `activity` table records who changed what, and only Admins can read it.
