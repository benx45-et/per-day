-- Runs on a plain local PostgreSQL with a small stand-in for Supabase's auth.
\set ON_ERROR_STOP on
create role anon; create role authenticated;
create schema auth;
create table auth.users (id uuid primary key, email text, raw_user_meta_data jsonb);
create function auth.uid() returns uuid language sql stable as
  $$ select nullif(current_setting('test.uid', true), '')::uuid $$;
grant usage on schema auth, public to anon, authenticated;
\i supabase/schema.sql

create function public.denied(q text, name text) returns void language plpgsql as $$
declare n bigint;
begin
  begin
    execute q; get diagnostics n = row_count;
  exception when others then raise notice 'PASS %', name; return;
  end;
  if n <> 0 then raise exception 'FAIL %', name; end if;
  raise notice 'PASS %', name;
end $$;
create function public.check_that(ok boolean, name text) returns void language plpgsql as $$
begin
  if ok is not true then raise exception 'FAIL %', name; end if;
  raise notice 'PASS %', name;
end $$;

insert into auth.users values
  ('00000000-0000-0000-0000-00000000000a', 'admin@test', '{}'),
  ('00000000-0000-0000-0000-00000000000b', 'b@test', '{"is_admin": true, "status": "approved"}'),
  ('00000000-0000-0000-0000-00000000000c', 'c@test', '{}');
select check_that(status = 'pending' and not is_admin, 'sign-up cannot self-approve') from profiles where email = 'b@test';
update profiles set is_admin = true, status = 'approved' where email = 'admin@test';

set role authenticated;
set test.uid = '00000000-0000-0000-0000-00000000000b';
select denied($q$update profiles set status='approved'$q$, 'user cannot approve self');
select denied($q$select admin_set_status('00000000-0000-0000-0000-00000000000b','approved')$q$, 'user cannot call admin action');
select denied($q$insert into user_data values ('00000000-0000-0000-0000-00000000000b','x')$q$, 'pending user cannot sync');
select check_that(count(*) = 1, 'user sees only own profile') from profiles;

set test.uid = '00000000-0000-0000-0000-00000000000a';
select admin_set_status('00000000-0000-0000-0000-00000000000b', 'approved');
select admin_set_status('00000000-0000-0000-0000-00000000000c', 'approved');
insert into content (id, category, level, title, main, published) values
  ('s1','vocab',0,'candid','honest', true), ('s2','vocab',0,'draft','not ready', false);
select check_that(count(*) >= 4, 'admin actions are logged') from audit_log;

set test.uid = '00000000-0000-0000-0000-00000000000b';
insert into user_data values ('00000000-0000-0000-0000-00000000000b','mine');
select check_that(count(*) = 1, 'approved user sees published only') from content;
select denied($q$delete from content$q$, 'user cannot delete shared content');
select denied($q$insert into content (id,category,level,title,main) values ('s3','vocab',0,'x','y')$q$, 'user cannot add shared content');
select check_that(count(*) = 0, 'user cannot read audit log') from audit_log;

set test.uid = '00000000-0000-0000-0000-00000000000c';
select check_that(count(*) = 0, 'cannot read others data') from user_data;
select denied($q$update user_data set data='hacked'$q$, 'cannot change others data');

set test.uid = '00000000-0000-0000-0000-00000000000a';
select admin_set_status('00000000-0000-0000-0000-00000000000b', 'suspended');
set test.uid = '00000000-0000-0000-0000-00000000000b';
select check_that(count(*) = 0, 'suspended user loses access') from user_data;

reset role; set role anon;
select denied($q$select * from profiles$q$, 'guest cannot read profiles');
