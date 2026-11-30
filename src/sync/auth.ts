// Account actions against Supabase. Every function returns a plain result so screens can show errors.
import { useStore } from '@/data/store';
import { BUILT_IN_CATEGORIES } from '@/data/seed';
import type { AccentKey, ModePreference } from '@/theme/tokens';
import type { Lang } from '@/i18n';
import { supabase } from './client';
import { staffEmail } from './config';
import { syncNow } from './sync';

export type Result = { ok: true } | { ok: false; error: string; needsHousehold?: boolean; needsConfirmation?: boolean };

const fail = (error: unknown): Result => ({ ok: false, error: error instanceof Error ? error.message : String(error) });

export async function signUp(email: string, password: string, name: string): Promise<Result> {
  const db = supabase();
  if (!db) return { ok: false, error: 'Server not configured' };
  const { data, error } = await db.auth.signUp({ email: email.trim(), password, options: { data: { name } } });
  if (error) return fail(error);
  if (!data.session) return { ok: false, error: 'confirm', needsConfirmation: true };
  return { ok: false, error: 'household', needsHousehold: true };
}

/** Admin email/password, or staff username/PIN. Loads the membership and starts syncing. */
export async function signIn(identifier: string, password: string, asStaff: boolean): Promise<Result> {
  const db = supabase();
  if (!db) return { ok: false, error: 'Server not configured' };
  const email = asStaff ? staffEmail(identifier) : identifier.trim();
  const { error } = await db.auth.signInWithPassword({ email, password });
  if (error) return fail(error);
  return loadMembership();
}

/** After sign-in: find the household this login belongs to and switch the app to it. */
export async function loadMembership(isNewHousehold = false): Promise<Result> {
  const db = supabase();
  if (!db) return { ok: false, error: 'Server not configured' };
  const { data: userData } = await db.auth.getUser();
  const user = userData.user;
  if (!user) return { ok: false, error: 'Not signed in' };
  const { data: member, error } = await db
    .from('household_members')
    .select('household_id, role, staff_id, display_name, property_ids')
    .eq('user_id', user.id)
    .maybeSingle();
  if (error) return fail(error);
  if (!member) return { ok: false, error: 'household', needsHousehold: true };
  const { data: household } = await db.from('households').select('name, name_ar').eq('id', member.household_id).maybeSingle();
  const store = useStore.getState();
  store.signInCloud({
    email: user.email ?? '',
    userId: user.id,
    householdId: member.household_id,
    role: member.role,
    staffId: member.staff_id ?? undefined,
    name: member.display_name || (user.user_metadata?.name as string | undefined),
    householdName: household?.name ?? '',
    householdNameAr: household?.name_ar ?? '',
  });
  if (member.role === 'staff' && member.staff_id) {
    // Staff can't read staff records (they hold salaries), so build a minimal one from the membership.
    const props: string[] = member.property_ids ?? [];
    store.applyRemote([
      {
        key: 'staff',
        id: member.staff_id,
        deleted: false,
        data: { id: member.staff_id, name: member.display_name || user.email || '', role: 'other', nationality: '', startDate: '', status: 'active', propertyIds: props, mainPropertyId: props[0] ?? '', salaryLevels: [], hue: 0 },
      },
    ]);
  }
  const { data: settings } = await db.from('user_settings').select('accent, mode, lang').eq('user_id', user.id).maybeSingle();
  if (settings) {
    store.setAccent(settings.accent as AccentKey);
    store.setMode(settings.mode as ModePreference);
    store.setLang(settings.lang as Lang);
  }
  if (isNewHousehold) {
    // Push the starting categories and the first property.
    const s = useStore.getState();
    for (const c of BUILT_IN_CATEGORIES) s.put('categories', c);
    for (const p of s.properties) s.put('properties', p);
  }
  await syncNow();
  return { ok: true };
}

export async function createHousehold(householdName: string, adminName: string): Promise<Result> {
  const db = supabase();
  if (!db) return { ok: false, error: 'Server not configured' };
  const { error } = await db.rpc('create_household', { household_name: householdName, admin_name: adminName });
  if (error) return fail(error);
  const res = await loadMembership(true);
  if (res.ok) {
    // A new household starts with one default property on this device. Save it so it reaches the server,
    // other Admins and the phone apps (staff point at it as their main property).
    const s = useStore.getState();
    for (const p of s.properties) s.put('properties', p, p.name);
  }
  return res;
}

export async function acceptInvite(code: string, name: string): Promise<Result> {
  const db = supabase();
  if (!db) return { ok: false, error: 'Server not configured' };
  const { error } = await db.rpc('accept_invite', { invite_code: code.trim(), member_name: name });
  if (error) return fail(error);
  return loadMembership();
}

export async function createInvite(): Promise<{ ok: true; code: string } | { ok: false; error: string }> {
  const db = supabase();
  const hid = useStore.getState().session.householdId;
  if (!db || !hid) return { ok: false, error: 'Not connected' };
  const { data, error } = await db.from('household_invites').insert({ household_id: hid }).select('code').single();
  if (error) return { ok: false, error: error.message };
  return { ok: true, code: data.code as string };
}

export async function signOutEverywhere() {
  const db = supabase();
  if (db) await db.auth.signOut();
  useStore.getState().signOut();
}

/** Create, reset or remove a staff login through the `staff-login` server function. */
export async function staffLogin(body: { action: 'create' | 'reset_pin' | 'remove'; staffId: string; username?: string; pin?: string; propertyIds?: string[]; displayName?: string }) {
  const db = supabase();
  if (!db) return { ok: false as const, error: 'Server not configured' };
  const { data, error } = await db.functions.invoke('staff-login', { body });
  if (error) return { ok: false as const, error: error.message };
  if (data?.error) return { ok: false as const, error: String(data.error) };
  return { ok: true as const, data };
}

/** Rename the household (English and Arabic). Connected Admins save it on the server; otherwise only on this device. */
export async function saveHouseholdNames(name: string, nameAr: string): Promise<Result> {
  const { session, setHouseholdName } = useStore.getState();
  const db = supabase();
  if (session.mode === 'cloud' && db && session.householdId) {
    const { error } = await db.from('households').update({ name: name.trim(), name_ar: nameAr.trim() }).eq('id', session.householdId);
    if (error) return fail(error);
  }
  setHouseholdName(name, nameAr);
  return { ok: true };
}
