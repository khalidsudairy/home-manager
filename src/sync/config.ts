// Supabase settings come from the build environment:
//   EXPO_PUBLIC_SUPABASE_URL=https://<project>.supabase.co
//   EXPO_PUBLIC_SUPABASE_ANON_KEY=<anon public key>
// The anon key is meant to be public; row-level security protects the data.
export const SUPABASE_URL = process.env.EXPO_PUBLIC_SUPABASE_URL ?? '';
export const SUPABASE_ANON_KEY = process.env.EXPO_PUBLIC_SUPABASE_ANON_KEY ?? '';

export const isServerConfigured = () => SUPABASE_URL.startsWith('https://') && SUPABASE_ANON_KEY.length > 20;

/** Staff sign in with a username; this is the email Supabase stores for them. No mail is ever sent to it. */
export const staffEmail = (username: string) => `${username.trim().toLowerCase()}@staff.home-manager.invalid`;
