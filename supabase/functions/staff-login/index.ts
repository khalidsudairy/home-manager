// Creates, resets or removes a staff member's login. Admins only.
// Staff sign in with `<username>@staff.home-manager.invalid` and a 6-digit PIN as the password.
// Deploy: supabase functions deploy staff-login
import { createClient } from 'jsr:@supabase/supabase-js@2';

import { corsHeaders, json } from '../_shared/cors.ts';

type Body = {
  action: 'create' | 'reset_pin' | 'remove';
  staffId: string;
  username?: string;
  pin?: string;
  propertyIds?: string[];
  displayName?: string;
};

const USERNAME = /^[a-z0-9][a-z0-9.]{2,29}$/;
const PIN = /^\d{6}$/;
const emailFor = (username: string) => `${username}@staff.home-manager.invalid`;

Deno.serve(async (req) => {
  if (req.method === 'OPTIONS') return new Response('ok', { headers: corsHeaders });
  if (req.method !== 'POST') return json({ error: 'Use POST' }, 405);

  const url = Deno.env.get('SUPABASE_URL')!;
  const anonKey = Deno.env.get('SUPABASE_ANON_KEY')!;
  const serviceKey = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY')!;

  // Who is calling?
  const caller = createClient(url, anonKey, { global: { headers: { Authorization: req.headers.get('Authorization') ?? '' } } });
  const { data: userData } = await caller.auth.getUser();
  const user = userData?.user;
  if (!user) return json({ error: 'Not signed in' }, 401);

  const admin = createClient(url, serviceKey, { auth: { persistSession: false } });
  const { data: me } = await admin.from('household_members').select('household_id, role').eq('user_id', user.id).maybeSingle();
  if (!me || me.role !== 'admin') return json({ error: 'Only Admins can manage staff logins' }, 403);
  const householdId: string = me.household_id;

  let body: Body;
  try {
    body = await req.json();
  } catch {
    return json({ error: 'Invalid JSON' }, 400);
  }
  if (!body.staffId) return json({ error: 'staffId is required' }, 400);

  const { data: existing } = await admin
    .from('household_members')
    .select('user_id')
    .eq('household_id', householdId)
    .eq('staff_id', body.staffId)
    .maybeSingle();

  if (body.action === 'create') {
    const username = (body.username ?? '').trim().toLowerCase();
    if (!USERNAME.test(username)) return json({ error: 'Username: 3–30 letters, numbers or dots' }, 400);
    if (!PIN.test(body.pin ?? '')) return json({ error: 'PIN must be 6 digits' }, 400);
    if (existing) return json({ error: 'This staff member already has a login' }, 409);

    const { data: created, error } = await admin.auth.admin.createUser({
      email: emailFor(username),
      password: body.pin!,
      email_confirm: true,
      user_metadata: { staffId: body.staffId, householdId, username },
    });
    if (error || !created.user) return json({ error: error?.message ?? 'Could not create login' }, 400);

    const { error: memberError } = await admin.from('household_members').insert({
      household_id: householdId,
      user_id: created.user.id,
      role: 'staff',
      staff_id: body.staffId,
      property_ids: body.propertyIds ?? [],
      display_name: body.displayName ?? '',
    });
    if (memberError) {
      await admin.auth.admin.deleteUser(created.user.id);
      return json({ error: memberError.message }, 400);
    }
    return json({ userId: created.user.id, username });
  }

  if (!existing) return json({ error: 'This staff member has no login' }, 404);

  if (body.action === 'reset_pin') {
    if (!PIN.test(body.pin ?? '')) return json({ error: 'PIN must be 6 digits' }, 400);
    const { error } = await admin.auth.admin.updateUserById(existing.user_id, { password: body.pin! });
    if (error) return json({ error: error.message }, 400);
    if (body.propertyIds) {
      await admin.from('household_members').update({ property_ids: body.propertyIds }).eq('household_id', householdId).eq('user_id', existing.user_id);
    }
    return json({ ok: true });
  }

  if (body.action === 'remove') {
    await admin.from('household_members').delete().eq('household_id', householdId).eq('user_id', existing.user_id);
    const { error } = await admin.auth.admin.deleteUser(existing.user_id);
    if (error) return json({ error: error.message }, 400);
    return json({ ok: true });
  }

  return json({ error: 'Unknown action' }, 400);
});
