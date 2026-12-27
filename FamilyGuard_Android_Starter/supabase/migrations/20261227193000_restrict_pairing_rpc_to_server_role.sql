revoke all on function public.create_device_pairing_code(uuid) from public, anon, authenticated;
revoke all on function public.redeem_device_pairing_code(text, text, text) from public, anon, authenticated;
grant execute on function public.create_device_pairing_code(uuid) to service_role;
grant execute on function public.redeem_device_pairing_code(text, text, text) to service_role;
