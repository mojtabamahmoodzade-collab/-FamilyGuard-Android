create extension if not exists pgcrypto with schema extensions;

create table public.device_pairing_codes (
 id uuid primary key default gen_random_uuid(),
 family_id uuid not null references public.family_groups(id) on delete cascade,
 code_hash text not null,
 created_by uuid not null references auth.users(id) on delete cascade,
 expires_at timestamptz not null,
 consumed_at timestamptz,
 created_at timestamptz not null default now()
);
create index device_pairing_codes_family_expiry_idx on public.device_pairing_codes(family_id,expires_at desc);
alter table public.device_pairing_codes enable row level security;
revoke all on public.device_pairing_codes from anon,authenticated;
grant select on public.device_pairing_codes to authenticated;
create policy "parents view own pairing requests" on public.device_pairing_codes
 for select to authenticated using(private.is_family_parent(family_id));

create or replace function public.create_device_pairing_code(p_family_id uuid)
returns table(pairing_code text, expires_at timestamptz)
language plpgsql security definer set search_path=''
as $$
declare v_code text; v_expiry timestamptz:=now()+interval '10 minutes';
begin
 if auth.uid() is null or not private.is_family_parent(p_family_id) then
  raise exception 'Parent access required';
 end if;
 v_code:=lpad((floor(random()*1000000))::int::text,6,'0');
 delete from public.device_pairing_codes
 where family_id=p_family_id and (expires_at<now() or consumed_at is not null);
 insert into public.device_pairing_codes(family_id,code_hash,created_by,expires_at)
 values(p_family_id,encode(extensions.digest(v_code,'sha256'),'hex'),auth.uid(),v_expiry);
 return query select v_code,v_expiry;
end $$;
revoke all on function public.create_device_pairing_code(uuid) from public,anon;
grant execute on function public.create_device_pairing_code(uuid) to authenticated;

create or replace function public.redeem_device_pairing_code(p_code text,p_child_name text,p_device_name text default 'Android')
returns uuid
language plpgsql security definer set search_path=''
as $$
declare v_code_row public.device_pairing_codes%rowtype;
 v_member_id uuid; v_device_id uuid;
begin
 if auth.uid() is null then raise exception 'Child account sign-in required'; end if;
 if p_code !~ '^[0-9]{6}$' then raise exception 'Invalid or expired pairing code'; end if;
 if p_child_name is null or char_length(trim(p_child_name)) not between 1 and 80 then
  raise exception 'Child name must be between 1 and 80 characters';
 end if;
 select * into v_code_row from public.device_pairing_codes
 where code_hash=encode(extensions.digest(p_code,'sha256'),'hex')
 and consumed_at is null and expires_at>now()
 for update;
 if not found then raise exception 'Invalid or expired pairing code'; end if;
 update public.device_pairing_codes set consumed_at=now() where id=v_code_row.id;
 insert into public.family_members(family_id,user_id,role,display_name)
 values(v_code_row.family_id,auth.uid(),'child',trim(p_child_name))
 returning id into v_member_id;
 insert into public.child_devices(family_id,member_id,device_name,consented_at)
 values(v_code_row.family_id,v_member_id,coalesce(nullif(trim(p_device_name),''),'Android'),now())
 returning id into v_device_id;
 return v_device_id;
end $$;
revoke all on function public.redeem_device_pairing_code(text,text,text) from public,anon;
grant execute on function public.redeem_device_pairing_code(text,text,text) to authenticated;
