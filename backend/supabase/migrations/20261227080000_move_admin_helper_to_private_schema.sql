-- Keep the SECURITY DEFINER admin helper outside PostgREST's exposed public schema.
-- The helper remains callable by authenticated users only because RLS policies use it.
create schema if not exists private;
revoke all on schema private from public, anon;
grant usage on schema private to authenticated, service_role;

create or replace function private.is_admin()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.admin_users a
    where a.user_id = (select auth.uid())
  );
$$;

revoke all on function private.is_admin() from public, anon;
grant execute on function private.is_admin() to authenticated, service_role;

alter policy "admin_read_profiles" on public.profiles
  using ((select private.is_admin()));
alter policy "admin_read_driver_profiles" on public.driver_profiles
  using ((select private.is_admin()));
alter policy "admin_read_vehicles" on public.vehicles
  using ((select private.is_admin()));
alter policy "admin_read_bookings" on public.bookings
  using ((select private.is_admin()));
alter policy "admin_read_locations" on public.driver_locations
  using ((select private.is_admin()));
alter policy "admin_read_trip_events" on public.trip_events
  using ((select private.is_admin()));
alter policy "admin_read_payments" on public.payments
  using ((select private.is_admin()));

revoke all on function public.is_admin() from public, anon, authenticated, service_role;
drop function public.is_admin();
