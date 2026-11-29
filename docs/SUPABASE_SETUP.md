# Connect your Supabase account

The app works on sample data until you do this. It takes about 10 minutes and you only do it once.

## 1. Create the database

1. Open your Supabase project, or create one in the Middle East region.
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
