drop function if exists public.create_family(text);
create or replace function private.create_family(p_name text) returns uuid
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
revoke all on function private.create_family(text) from public,anon;
grant execute on function private.create_family(text) to authenticated;
