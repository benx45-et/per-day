-- Per Day backend. Run the whole file once in Supabase: SQL Editor > New query > Run.

create table public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  email text not null,
  full_name text not null default '',
  status text not null default 'pending'
    check (status in ('pending','approved','rejected','suspended')),
  is_admin boolean not null default false,
  created_at timestamptz not null default now()
);

create table public.content (
  id text primary key check (id !~ '[~]' and id !~ '^u-'),
  category text not null check (category in ('vocab','grammar','math')),
  level int not null check (level between 0 and 2),
  title text not null check (title <> '' and title !~ '[~\n]'),
  kind text not null default '' check (kind !~ '[~\n]'),
  main text not null check (main <> '' and main !~ '[~\n]'),
  second text not null default '' check (second !~ '[~\n]'),
  third text not null default '' check (third !~ '[~\n]'),
  example text not null default '' check (example !~ '[~\n]'),
  published boolean not null default false
);
create unique index content_no_duplicates on public.content (category, lower(title));

create table public.user_data (
  user_id uuid primary key references public.profiles(id) on delete cascade,
  data text not null check (length(data) < 2000000),
  updated_at timestamptz not null default now()
);

create table public.app_settings (
  key text primary key check (key in ('target.vocab','target.grammar','target.math','reminder_message')),
  value text not null
);

create table public.audit_log (
  id bigint generated always as identity primary key,
  admin_id uuid,
  action text not null,
  target text not null,
  at timestamptz not null default now()
);

create function public.is_admin() returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.profiles
    where id = auth.uid() and is_admin and status = 'approved')
$$;

create function public.is_approved() returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.profiles
    where id = auth.uid() and status = 'approved')
$$;

-- Every new account starts as pending and is never an admin.
create function public.new_profile() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  insert into public.profiles (id, email, full_name)
  values (new.id, new.email, coalesce(new.raw_user_meta_data ->> 'full_name', ''));
  return new;
end $$;
create trigger on_new_user after insert on auth.users
  for each row execute function public.new_profile();

-- The only way the app can change an account's status.
create function public.admin_set_status(target uuid, new_status text) returns void
language plpgsql security definer set search_path = '' as $$
begin
  if not public.is_admin() then raise exception 'Not allowed'; end if;
  if target = auth.uid() then raise exception 'You cannot change your own status'; end if;
  update public.profiles set status = new_status where id = target;
  insert into public.audit_log (admin_id, action, target)
  values (auth.uid(), 'status: ' || new_status, target::text);
end $$;

create function public.log_change() returns trigger
language plpgsql security definer set search_path = '' as $$
declare r jsonb := to_jsonb(coalesce(new, old));
begin
  insert into public.audit_log (admin_id, action, target)
  values (auth.uid(), lower(tg_op) || ' ' || tg_table_name, coalesce(r ->> 'id', r ->> 'key'));
  return coalesce(new, old);
end $$;
create trigger content_audit after insert or update or delete on public.content
  for each row execute function public.log_change();
create trigger settings_audit after insert or update or delete on public.app_settings
  for each row execute function public.log_change();

alter table public.profiles enable row level security;
alter table public.content enable row level security;
alter table public.user_data enable row level security;
alter table public.app_settings enable row level security;
alter table public.audit_log enable row level security;

revoke all on public.profiles, public.content, public.user_data,
  public.app_settings, public.audit_log from anon, authenticated;
grant select on public.profiles, public.audit_log to authenticated;
grant select, insert, update, delete on public.content, public.app_settings, public.user_data to authenticated;
revoke execute on function public.admin_set_status(uuid, text) from public, anon;
grant execute on function public.admin_set_status(uuid, text) to authenticated;

create policy read_profiles on public.profiles for select to authenticated
  using (id = auth.uid() or public.is_admin());
create policy read_content on public.content for select to authenticated
  using ((published and public.is_approved()) or public.is_admin());
create policy admin_content on public.content for all to authenticated
  using (public.is_admin()) with check (public.is_admin());
create policy own_data on public.user_data for all to authenticated
  using (user_id = auth.uid() and public.is_approved())
  with check (user_id = auth.uid() and public.is_approved());
create policy read_settings on public.app_settings for select to authenticated
  using (public.is_approved());
create policy admin_settings on public.app_settings for all to authenticated
  using (public.is_admin()) with check (public.is_admin());
create policy admin_log on public.audit_log for select to authenticated
  using (public.is_admin());
