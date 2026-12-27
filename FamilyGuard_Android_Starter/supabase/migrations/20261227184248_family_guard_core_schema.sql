create schema if not exists private;
revoke all on schema private from public, anon, authenticated;
grant usage on schema private to authenticated;

create table public.family_groups (
 id uuid primary key default gen_random_uuid(),
 name text not null check (char_length(name) between 1 and 80),
 created_by uuid not null references auth.users(id) on delete restrict,
 plan text not null default 'free' check (plan in ('free','pro')),
 trial_started_at timestamptz not null default now(),
 trial_ends_at timestamptz not null default (now() + interval '10 days'),
 subscription_status text not null default 'trial' check (subscription_status in ('trial','active','expired','free')),
 created_at timestamptz not null default now()
);
create table public.family_members (
 id uuid primary key default gen_random_uuid(),
 family_id uuid not null references public.family_groups(id) on delete cascade,
 user_id uuid references auth.users(id) on delete set null,
 role text not null check (role in ('parent','child')),
 display_name text not null check (char_length(display_name) between 1 and 80),
 created_at timestamptz not null default now()
);
create unique index family_members_family_user_unique on public.family_members(family_id,user_id) where user_id is not null;
create index family_members_user_idx on public.family_members(user_id);

create table public.child_devices (
 id uuid primary key default gen_random_uuid(),
 family_id uuid not null references public.family_groups(id) on delete cascade,
 member_id uuid not null references public.family_members(id) on delete cascade,
 device_name text not null default 'Android',
 platform text not null default 'android' check (platform = 'android'),
 last_seen_at timestamptz,
 location_sharing_enabled boolean not null default false,
 usage_sharing_enabled boolean not null default false,
 consented_at timestamptz,
 revoked_at timestamptz,
 created_at timestamptz not null default now(),
 unique(id,family_id)
);
create index child_devices_member_idx on public.child_devices(member_id);

create table public.location_points (
 id uuid primary key default gen_random_uuid(),
 family_id uuid not null references public.family_groups(id) on delete cascade,
 device_id uuid not null references public.child_devices(id) on delete cascade,
 latitude double precision not null check (latitude between -90 and 90),
 longitude double precision not null check (longitude between -180 and 180),
 accuracy_m double precision check (accuracy_m is null or accuracy_m >= 0),
 recorded_at timestamptz not null,
 created_at timestamptz not null default now()
);
create index location_points_device_time_idx on public.location_points(device_id,recorded_at desc);

create table public.usage_summaries (
 id uuid primary key default gen_random_uuid(),
 family_id uuid not null references public.family_groups(id) on delete cascade,
 device_id uuid not null references public.child_devices(id) on delete cascade,
 app_package text not null,
 app_label text not null,
 duration_seconds integer not null check (duration_seconds >= 0),
 period_start timestamptz not null,
 period_end timestamptz not null,
 created_at timestamptz not null default now(),
 check (period_end > period_start)
);
create index usage_summaries_device_period_idx on public.usage_summaries(device_id,period_start desc);

create table public.family_schedules (
 id uuid primary key default gen_random_uuid(),
 family_id uuid not null references public.family_groups(id) on delete cascade,
 member_id uuid not null references public.family_members(id) on delete cascade,
 title text not null check (char_length(title) between 1 and 100),
 days_of_week smallint[] not null default array[1,2,3,4,5,6,7]::smallint[],
 start_local time not null,
 end_local time not null,
 timezone text not null default 'Europe/Berlin',
 enabled boolean not null default true,
 created_by uuid not null references auth.users(id),
 created_at timestamptz not null default now(),
 check (array_length(days_of_week,1) between 1 and 7),
 check (start_local <> end_local)
);
create table public.family_notifications (
 id uuid primary key default gen_random_uuid(),
 family_id uuid not null references public.family_groups(id) on delete cascade,
 recipient_user_id uuid not null references auth.users(id) on delete cascade,
 event_type text not null,
 title text not null,
 body text not null,
 read_at timestamptz,
 created_at timestamptz not null default now()
);
create index family_notifications_recipient_idx on public.family_notifications(recipient_user_id,created_at desc);

create table public.family_subscriptions (
 id uuid primary key default gen_random_uuid(),
 family_id uuid not null unique references public.family_groups(id) on delete cascade,
 provider text,
 provider_customer_id text,
 provider_subscription_id text,
 status text not null default 'trial' check (status in ('trial','active','past_due','canceled','expired','free')),
 current_period_end timestamptz,
 updated_at timestamptz not null default now()
);

create function private.is_family_parent(p_family_id uuid) returns boolean
language sql stable security definer set search_path=''
as $$ select exists(select 1 from public.family_members m where m.family_id=p_family_id and m.user_id=(select auth.uid()) and m.role='parent') $$;
create function private.is_family_member(p_family_id uuid) returns boolean
language sql stable security definer set search_path=''
as $$ select exists(select 1 from public.family_members m where m.family_id=p_family_id and m.user_id=(select auth.uid())) $$;
create function private.is_device_owner(p_device_id uuid) returns boolean
language sql stable security definer set search_path=''
as $$ select exists(select 1 from public.child_devices d join public.family_members m on m.id=d.member_id where d.id=p_device_id and m.user_id=(select auth.uid()) and d.revoked_at is null) $$;
revoke all on function private.is_family_parent(uuid) from public,anon;
revoke all on function private.is_family_member(uuid) from public,anon;
revoke all on function private.is_device_owner(uuid) from public,anon;
grant execute on function private.is_family_parent(uuid) to authenticated;
grant execute on function private.is_family_member(uuid) to authenticated;
grant execute on function private.is_device_owner(uuid) to authenticated;

create function public.create_family(p_name text) returns uuid
language plpgsql security definer set search_path=''
as $$
declare v_user_id uuid:=auth.uid(); v_family_id uuid;
begin
 if v_user_id is null then raise exception 'Authentication required'; end if;
 if p_name is null or char_length(trim(p_name)) not between 1 and 80 then raise exception 'Family name must be between 1 and 80 characters'; end if;
 insert into public.family_groups(name,created_by) values(trim(p_name),v_user_id) returning id into v_family_id;
 insert into public.family_members(family_id,user_id,role,display_name) values(v_family_id,v_user_id,'parent','والد');
 return v_family_id;
end $$;
revoke all on function public.create_family(text) from public,anon;
grant execute on function public.create_family(text) to authenticated;

alter table public.family_groups enable row level security;
alter table public.family_members enable row level security;
alter table public.child_devices enable row level security;
alter table public.location_points enable row level security;
alter table public.usage_summaries enable row level security;
alter table public.family_schedules enable row level security;
alter table public.family_notifications enable row level security;
alter table public.family_subscriptions enable row level security;

create policy "family members can read their family" on public.family_groups for select to authenticated using(private.is_family_member(id));
create policy "authenticated users create own family" on public.family_groups for insert to authenticated with check(created_by=(select auth.uid()));
create policy "parents update their family" on public.family_groups for update to authenticated using(private.is_family_parent(id)) with check(private.is_family_parent(id));

create policy "members read family directory" on public.family_members for select to authenticated using(private.is_family_member(family_id));
create policy "parents add family profiles" on public.family_members for insert to authenticated with check(private.is_family_parent(family_id) and (user_id is null or user_id=(select auth.uid())));
create policy "parents update family profiles" on public.family_members for update to authenticated using(private.is_family_parent(family_id)) with check(private.is_family_parent(family_id));

create policy "family members read registered devices" on public.child_devices for select to authenticated using(private.is_family_parent(family_id) or private.is_device_owner(id));
create policy "parents register child devices" on public.child_devices for insert to authenticated with check(private.is_family_parent(family_id));
create policy "parents or device owner update device consent" on public.child_devices for update to authenticated using(private.is_family_parent(family_id) or private.is_device_owner(id)) with check(private.is_family_parent(family_id) or private.is_device_owner(id));

create policy "visible shared locations only" on public.location_points for select to authenticated using(
 private.is_device_owner(device_id) or (
  private.is_family_parent(family_id) and exists(select 1 from public.child_devices d where d.id=location_points.device_id and d.family_id=location_points.family_id and d.location_sharing_enabled=true and d.revoked_at is null)
 )
);
create policy "device owner uploads location while sharing is enabled" on public.location_points for insert to authenticated with check(
 private.is_device_owner(device_id) and exists(select 1 from public.child_devices d where d.id=location_points.device_id and d.family_id=location_points.family_id and d.location_sharing_enabled=true and d.revoked_at is null)
);

create policy "visible usage summaries only" on public.usage_summaries for select to authenticated using(
 private.is_device_owner(device_id) or (
  private.is_family_parent(family_id) and exists(select 1 from public.child_devices d where d.id=usage_summaries.device_id and d.family_id=usage_summaries.family_id and d.usage_sharing_enabled=true and d.revoked_at is null)
 )
);
create policy "device owner uploads usage while sharing is enabled" on public.usage_summaries for insert to authenticated with check(
 private.is_device_owner(device_id) and exists(select 1 from public.child_devices d where d.id=usage_summaries.device_id and d.family_id=usage_summaries.family_id and d.usage_sharing_enabled=true and d.revoked_at is null)
);

create policy "parents manage schedules" on public.family_schedules for all to authenticated using(private.is_family_parent(family_id)) with check(private.is_family_parent(family_id) and created_by=(select auth.uid()));
create policy "child reads own schedules" on public.family_schedules for select to authenticated using(exists(select 1 from public.family_members m where m.id=family_schedules.member_id and m.family_id=family_schedules.family_id and m.user_id=(select auth.uid())));

create policy "users read own notifications" on public.family_notifications for select to authenticated using(recipient_user_id=(select auth.uid()));
create policy "users mark own notifications read" on public.family_notifications for update to authenticated using(recipient_user_id=(select auth.uid())) with check(recipient_user_id=(select auth.uid()));
create policy "parents read subscription status" on public.family_subscriptions for select to authenticated using(private.is_family_parent(family_id));

grant select,insert,update on public.family_groups to authenticated;
grant select,insert,update on public.family_members to authenticated;
grant select,insert,update on public.child_devices to authenticated;
grant select,insert on public.location_points to authenticated;
grant select,insert on public.usage_summaries to authenticated;
grant select,insert,update,delete on public.family_schedules to authenticated;
grant select,update on public.family_notifications to authenticated;
grant select on public.family_subscriptions to authenticated;
