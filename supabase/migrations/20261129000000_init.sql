-- Home Manager: initial schema.
-- Apply with `supabase db push`, or paste into the Supabase SQL editor.
--
-- Design: a small set of relational tables for households, membership and invites, plus one
-- `records` table that stores every app object as JSON (see docs/DATA_MODEL.md). Row-level
-- security decides, per collection, what Admins and Staff can read and write.

create extension if not exists pgcrypto;

-- ---------------------------------------------------------------------------
-- Households and membership
-- ---------------------------------------------------------------------------

create table public.households (
  id uuid primary key default gen_random_uuid(),
  name text not null default '',
  name_ar text not null default '',  -- optional Arabic name, used in Arabic text such as the clearance letter
  created_by uuid references auth.users (id) on delete set null default auth.uid(),
  created_at timestamptz not null default now()
);

create table public.household_members (
  household_id uuid not null references public.households (id) on delete cascade,
  user_id uuid not null references auth.users (id) on delete cascade,
  role text not null check (role in ('admin', 'staff')),
  display_name text not null default '',
  -- For staff: the `staff` record this login belongs to, and the properties they work at.
  staff_id text,
  property_ids text[] not null default '{}',
  created_at timestamptz not null default now(),
  primary key (household_id, user_id),
  -- Decision: one login belongs to one household.
  unique (user_id)
);

create table public.household_invites (
  code text primary key default encode(gen_random_bytes(9), 'base64'),
  household_id uuid not null references public.households (id) on delete cascade,
  role text not null default 'admin' check (role in ('admin')),
  email text,
  created_by uuid references auth.users (id) on delete set null default auth.uid(),
  expires_at timestamptz not null default now() + interval '14 days',
  used_by uuid references auth.users (id) on delete set null,
  used_at timestamptz
);

create table public.user_settings (
  user_id uuid primary key references auth.users (id) on delete cascade default auth.uid(),
  accent text not null default 'coral',
  mode text not null default 'system' check (mode in ('system', 'light', 'dark')),
  lang text not null default 'en' check (lang in ('en', 'ar')),
  updated_at timestamptz not null default now()
);

-- ---------------------------------------------------------------------------
-- App data: one JSON document per object
-- ---------------------------------------------------------------------------

create table public.records (
  household_id uuid not null references public.households (id) on delete cascade,
  collection text not null,
  id text not null,
  data jsonb not null,
  created_by uuid references auth.users (id) on delete set null default auth.uid(),
  updated_at timestamptz not null default now(),
  deleted boolean not null default false,
  primary key (household_id, collection, id)
);

create index records_sync_idx on public.records (household_id, updated_at);

-- Server-side activity log: who changed what. Written by a trigger, readable by Admins only.
create table public.activity (
  id bigint generated always as identity primary key,
  household_id uuid not null references public.households (id) on delete cascade,
  user_id uuid,
  collection text not null,
  record_id text not null,
  action text not null check (action in ('add', 'change', 'delete')),
  at timestamptz not null default now()
);

create index activity_household_idx on public.activity (household_id, at desc);

-- ---------------------------------------------------------------------------
-- Helper functions (security definer so policies can call them without recursion)
-- ---------------------------------------------------------------------------

create or replace function public.is_member(hid uuid) returns boolean
language sql stable security definer set search_path = public as $$
  select exists (select 1 from household_members where household_id = hid and user_id = auth.uid());
$$;

create or replace function public.is_admin(hid uuid) returns boolean
language sql stable security definer set search_path = public as $$
  select exists (select 1 from household_members where household_id = hid and user_id = auth.uid() and role = 'admin');
$$;

create or replace function public.my_staff_id(hid uuid) returns text
language sql stable security definer set search_path = public as $$
  select staff_id from household_members where household_id = hid and user_id = auth.uid() and role = 'staff';
$$;

create or replace function public.my_property_ids(hid uuid) returns text[]
language sql stable security definer set search_path = public as $$
  select coalesce((select property_ids from household_members where household_id = hid and user_id = auth.uid()), '{}');
$$;

-- What a staff login may read. Everything else is Admin-only.
--   properties, categories, stores ............ readable (names only, needed for forms)
--   assets ..................................... at their properties (prices live in asset_costs)
--   inventory_items, shopping_items, stock_checks  at their properties
--   staff_tasks ................................ assigned to them
--   task_completions, expenses, problem_reports  their own
--   cash_transactions .......................... their own float
create or replace function public.staff_can_read(hid uuid, coll text, doc jsonb, author uuid) returns boolean
language sql stable security definer set search_path = public as $$
  select case
    when coll in ('properties', 'categories', 'stores') then true
    when coll in ('assets', 'inventory_items', 'shopping_items', 'stock_checks') then (doc ->> 'propertyId') = any (my_property_ids(hid))
    when coll = 'staff_tasks' then (doc ->> 'staffId') = my_staff_id(hid)
    when coll = 'cash_transactions' then (doc ->> 'staffId') = my_staff_id(hid)
    when coll in ('task_completions', 'expenses', 'problem_reports') then author = auth.uid()
    else false
  end;
$$;

create or replace function public.staff_can_write(hid uuid, coll text, doc jsonb) returns boolean
language sql stable security definer set search_path = public as $$
  select case
    when coll = 'expenses' then (doc ->> 'status') = 'pending' and (doc ->> 'propertyId') = any (my_property_ids(hid))
    when coll in ('inventory_items', 'shopping_items', 'problem_reports', 'stock_checks') then (doc ->> 'propertyId') = any (my_property_ids(hid))
    when coll = 'task_completions' then true
    else false
  end;
$$;

-- ---------------------------------------------------------------------------
-- Row-level security
-- ---------------------------------------------------------------------------

alter table public.households enable row level security;
alter table public.household_members enable row level security;
alter table public.household_invites enable row level security;
alter table public.user_settings enable row level security;
alter table public.records enable row level security;
alter table public.activity enable row level security;

create policy "members read their household" on public.households
  for select using (is_member(id));
create policy "admins rename their household" on public.households
  for update using (is_admin(id)) with check (is_admin(id));

create policy "members read membership" on public.household_members
  for select using (is_member(household_id));
create policy "admins manage membership" on public.household_members
  for update using (is_admin(household_id)) with check (is_admin(household_id));
create policy "admins remove members" on public.household_members
  for delete using (is_admin(household_id) and user_id <> auth.uid());

create policy "admins manage invites" on public.household_invites
  for all using (is_admin(household_id)) with check (is_admin(household_id));

create policy "own settings" on public.user_settings
  for all using (user_id = auth.uid()) with check (user_id = auth.uid());

create policy "read records" on public.records
  for select using (
    is_admin(household_id)
    or (is_member(household_id) and staff_can_read(household_id, collection, data, created_by))
  );

create policy "admins write records" on public.records
  for insert with check (is_admin(household_id));
create policy "admins update records" on public.records
  for update using (is_admin(household_id)) with check (is_admin(household_id));

create policy "staff add records" on public.records
  for insert with check (
    not is_admin(household_id) and is_member(household_id)
    and created_by = auth.uid()
    and staff_can_write(household_id, collection, data)
  );
-- Staff may change their own records, and shared stock and shopping items at their properties
-- (counting stock and ticking items off a list someone else added).
create policy "staff update records" on public.records
  for update using (
    not is_admin(household_id) and is_member(household_id)
    and (created_by = auth.uid() or collection in ('inventory_items', 'shopping_items'))
    and staff_can_read(household_id, collection, data, created_by)
  ) with check (
    staff_can_write(household_id, collection, data)
  );

-- Nobody hard-deletes records from the app; deletes are `deleted = true` so other devices sync them.

create policy "admins read activity" on public.activity
  for select using (is_admin(household_id));

-- ---------------------------------------------------------------------------
-- Triggers
-- ---------------------------------------------------------------------------

create or replace function public.touch_record() returns trigger
language plpgsql as $$
begin
  new.updated_at := now();
  if tg_op = 'UPDATE' then
    new.created_by := old.created_by; -- authorship never changes
  end if;
  return new;
end;
$$;

create trigger records_touch before insert or update on public.records
  for each row execute function public.touch_record();

create or replace function public.log_activity() returns trigger
language plpgsql security definer set search_path = public as $$
begin
  insert into activity (household_id, user_id, collection, record_id, action)
  values (
    new.household_id,
    auth.uid(),
    new.collection,
    new.id,
    case when tg_op = 'INSERT' then 'add' when new.deleted and not old.deleted then 'delete' else 'change' end
  );
  return new;
end;
$$;

create trigger records_activity after insert or update on public.records
  for each row execute function public.log_activity();

-- ---------------------------------------------------------------------------
-- Functions the app calls
-- ---------------------------------------------------------------------------

-- Creates a household with the caller as its first Admin. Fails if the caller already belongs to one.
create or replace function public.create_household(household_name text, admin_name text default '')
returns uuid
language plpgsql security definer set search_path = public as $$
declare
  hid uuid;
begin
  if auth.uid() is null then
    raise exception 'Not signed in';
  end if;
  if exists (select 1 from household_members where user_id = auth.uid()) then
    raise exception 'This login already belongs to a household';
  end if;
  insert into households (name, created_by) values (coalesce(household_name, ''), auth.uid()) returning id into hid;
  insert into household_members (household_id, user_id, role, display_name) values (hid, auth.uid(), 'admin', coalesce(admin_name, ''));
  return hid;
end;
$$;

-- Joins a household as an Admin using an invite code (for a spouse or another Admin).
create or replace function public.accept_invite(invite_code text, member_name text default '')
returns uuid
language plpgsql security definer set search_path = public as $$
declare
  inv household_invites%rowtype;
begin
  if auth.uid() is null then
    raise exception 'Not signed in';
  end if;
  select * into inv from household_invites where code = invite_code and used_at is null and expires_at > now() for update;
  if not found then
    raise exception 'This invite is not valid any more';
  end if;
  if exists (select 1 from household_members where user_id = auth.uid()) then
    raise exception 'This login already belongs to a household';
  end if;
  insert into household_members (household_id, user_id, role, display_name) values (inv.household_id, auth.uid(), inv.role, coalesce(member_name, ''));
  update household_invites set used_by = auth.uid(), used_at = now() where code = invite_code;
  return inv.household_id;
end;
$$;

grant execute on function public.create_household(text, text) to authenticated;
grant execute on function public.accept_invite(text, text) to authenticated;

-- ---------------------------------------------------------------------------
-- File storage: one private bucket, one folder per household
--   <household_id>/staff/<staffId>/...      Admins only
--   <household_id>/assets/<assetId>/...     Admins only
--   <household_id>/receipts/<userId>/...    Admins, and the staff member who uploaded
-- ---------------------------------------------------------------------------

insert into storage.buckets (id, name, public) values ('household-files', 'household-files', false)
on conflict (id) do nothing;

create policy "admins read files" on storage.objects for select
  using (bucket_id = 'household-files' and is_admin(((storage.foldername(name))[1])::uuid));
create policy "admins write files" on storage.objects for insert
  with check (bucket_id = 'household-files' and is_admin(((storage.foldername(name))[1])::uuid));
create policy "admins change files" on storage.objects for update
  using (bucket_id = 'household-files' and is_admin(((storage.foldername(name))[1])::uuid));
create policy "admins delete files" on storage.objects for delete
  using (bucket_id = 'household-files' and is_admin(((storage.foldername(name))[1])::uuid));

create policy "staff upload own receipts" on storage.objects for insert
  with check (
    bucket_id = 'household-files'
    and is_member(((storage.foldername(name))[1])::uuid)
    and (storage.foldername(name))[2] = 'receipts'
    and (storage.foldername(name))[3] = auth.uid()::text
  );
create policy "staff read own receipts" on storage.objects for select
  using (
    bucket_id = 'household-files'
    and is_member(((storage.foldername(name))[1])::uuid)
    and (storage.foldername(name))[2] = 'receipts'
    and (storage.foldername(name))[3] = auth.uid()::text
  );
