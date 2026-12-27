-- Momo & Mimi Taxi baseline schema (review before applying to a real project).
-- This is a bootstrap SQL script, not an applied migration. Keep all privileged
-- operations server-side and never put service_role credentials in mobile/web clients.

create extension if not exists pgcrypto;

create type public.booking_status as enum (
  'SEARCHING',
  'DRIVER_ASSIGNED',
  'DRIVER_ARRIVING',
  'DRIVER_ARRIVED',
  'TRIP_STARTED',
  'TRIP_COMPLETED',
  'PAYMENT_COMPLETED',
  'CANCELLED',
  'NO_DRIVER_FOUND',
  'PAYMENT_FAILED'
);

create type public.driver_review_status as enum ('PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED');

create table public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  display_name text not null default '',
  phone_e164 text,
  locale text not null default 'my' check (locale in ('my', 'en')),
  avatar_path text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table public.driver_profiles (
  user_id uuid primary key references auth.users(id) on delete cascade,
  review_status public.driver_review_status not null default 'PENDING',
  is_online boolean not null default false,
  rating numeric(3,2) not null default 5.00 check (rating between 0 and 5),
  completed_trips integer not null default 0 check (completed_trips >= 0),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table public.vehicles (
  id uuid primary key default gen_random_uuid(),
  driver_id uuid not null references public.driver_profiles(user_id) on delete cascade,
  make text not null,
  model text not null,
  color text not null,
  plate_number text not null,
  seats smallint not null default 4 check (seats between 1 and 12),
  created_at timestamptz not null default now(),
  unique (driver_id, plate_number)
);

create table public.service_zones (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  city text not null,
  is_active boolean not null default true,
  created_at timestamptz not null default now()
);

create table public.fare_rules (
  id uuid primary key default gen_random_uuid(),
  zone_id uuid references public.service_zones(id) on delete restrict,
  currency char(3) not null default 'MMK' check (currency = 'MMK'),
  base_fare numeric(12,2) not null check (base_fare >= 0),
  per_km numeric(12,2) not null check (per_km >= 0),
  per_minute numeric(12,2) not null default 0 check (per_minute >= 0),
  minimum_fare numeric(12,2) not null check (minimum_fare >= 0),
  is_active boolean not null default false,
  effective_from timestamptz not null default now(),
  created_at timestamptz not null default now()
);

create table public.bookings (
  id uuid primary key default gen_random_uuid(),
  passenger_id uuid not null references auth.users(id) on delete restrict,
  driver_id uuid references public.driver_profiles(user_id) on delete set null,
  zone_id uuid references public.service_zones(id) on delete set null,
  status public.booking_status not null default 'SEARCHING',
  pickup_label text not null,
  pickup_lat double precision not null check (pickup_lat between -90 and 90),
  pickup_lng double precision not null check (pickup_lng between -180 and 180),
  destination_label text not null,
  destination_lat double precision not null check (destination_lat between -90 and 90),
  destination_lng double precision not null check (destination_lng between -180 and 180),
  estimated_distance_km numeric(8,2),
  estimated_duration_minutes integer,
  estimated_fare_mmk numeric(12,2),
  final_fare_mmk numeric(12,2),
  passenger_note text,
  requested_at timestamptz not null default now(),
  assigned_at timestamptz,
  trip_started_at timestamptz,
  trip_completed_at timestamptz,
  cancelled_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table public.driver_locations (
  driver_id uuid primary key references public.driver_profiles(user_id) on delete cascade,
  latitude double precision not null check (latitude between -90 and 90),
  longitude double precision not null check (longitude between -180 and 180),
  heading_degrees real check (heading_degrees is null or heading_degrees between 0 and 360),
  accuracy_meters real check (accuracy_meters is null or accuracy_meters >= 0),
  recorded_at timestamptz not null default now()
);

create table public.trip_events (
  id uuid primary key default gen_random_uuid(),
  booking_id uuid not null references public.bookings(id) on delete cascade,
  actor_id uuid references auth.users(id) on delete set null,
  event_type text not null,
  details jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);

create table public.payments (
  id uuid primary key default gen_random_uuid(),
  booking_id uuid not null unique references public.bookings(id) on delete restrict,
  passenger_id uuid not null references auth.users(id) on delete restrict,
  method text not null default 'CASH' check (method in ('CASH')),
  amount_mmk numeric(12,2) not null check (amount_mmk >= 0),
  status text not null default 'PENDING' check (status in ('PENDING', 'COLLECTED', 'FAILED', 'REFUNDED')),
  collected_at timestamptz,
  created_at timestamptz not null default now()
);

create table public.device_push_tokens (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  token text not null unique check (char_length(token) between 32 and 4096),
  platform text not null default 'android' check (platform in ('android')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index device_push_tokens_user_idx on public.device_push_tokens(user_id);

create index bookings_passenger_created_idx on public.bookings(passenger_id, created_at desc);
create index bookings_driver_status_idx on public.bookings(driver_id, status);
create index bookings_searching_idx on public.bookings(status, requested_at) where status = 'SEARCHING';
create index driver_locations_recorded_idx on public.driver_locations(recorded_at desc);
create index trip_events_booking_created_idx on public.trip_events(booking_id, created_at);

-- Enable RLS on every exposed public table.
alter table public.profiles enable row level security;
alter table public.driver_profiles enable row level security;
alter table public.vehicles enable row level security;
alter table public.service_zones enable row level security;
alter table public.fare_rules enable row level security;
alter table public.bookings enable row level security;
alter table public.driver_locations enable row level security;
alter table public.trip_events enable row level security;
alter table public.payments enable row level security;
alter table public.device_push_tokens enable row level security;

-- Explicit grants: no anonymous access. RLS policies below restrict rows.
revoke all on all tables in schema public from anon, authenticated;
grant select, insert, update on public.profiles to authenticated;
grant select on public.driver_profiles to authenticated;
-- A driver may create only their own application row; approval/online flags remain server-managed.
grant insert (user_id) on public.driver_profiles to authenticated;
grant select, insert, update on public.vehicles to authenticated;
grant select on public.service_zones, public.fare_rules to authenticated;
grant select on public.bookings to authenticated;
-- Clients may submit only request details. Assignment, status, timestamps and fare fields are server-managed.
grant insert (
  passenger_id, zone_id, pickup_label, pickup_lat, pickup_lng,
  destination_label, destination_lat, destination_lng, passenger_note
) on public.bookings to authenticated;
grant select, insert, update on public.driver_locations to authenticated;
grant select on public.trip_events to authenticated;
-- Payment writes and push-token writes are intentionally server-only in the initial release.
grant select on public.payments to authenticated;
revoke all on public.device_push_tokens from anon, authenticated;
-- Edge Functions use the server-only service role for privileged operations.
grant all on public.profiles, public.driver_profiles, public.vehicles,
  public.service_zones, public.fare_rules, public.bookings,
  public.driver_locations, public.trip_events, public.payments, public.device_push_tokens
  to service_role;

create policy "profile_read_self" on public.profiles
  for select to authenticated using ((select auth.uid()) = id);
create policy "profile_insert_self" on public.profiles
  for insert to authenticated with check ((select auth.uid()) = id);
create policy "profile_update_self" on public.profiles
  for update to authenticated using ((select auth.uid()) = id)
  with check ((select auth.uid()) = id);

create policy "driver_profile_read_self" on public.driver_profiles
  for select to authenticated using ((select auth.uid()) = user_id);
create policy "driver_profile_apply_self" on public.driver_profiles
  for insert to authenticated with check ((select auth.uid()) = user_id);

create policy "vehicle_read_owner" on public.vehicles
  for select to authenticated using ((select auth.uid()) = driver_id);
create policy "vehicle_insert_owner" on public.vehicles
  for insert to authenticated with check ((select auth.uid()) = driver_id);
create policy "vehicle_update_owner" on public.vehicles
  for update to authenticated using ((select auth.uid()) = driver_id)
  with check ((select auth.uid()) = driver_id);

create policy "active_zones_read" on public.service_zones
  for select to authenticated using (is_active);
create policy "active_fares_read" on public.fare_rules
  for select to authenticated using (
    is_active and effective_from <= now()
  );

create policy "booking_read_passenger_or_driver" on public.bookings
  for select to authenticated using (
    passenger_id = (select auth.uid()) or driver_id = (select auth.uid())
  );
create policy "passenger_create_booking" on public.bookings
  for insert to authenticated with check (
    passenger_id = (select auth.uid())
    and driver_id is null
    and status = 'SEARCHING'
  );

create policy "driver_location_read_authorized" on public.driver_locations
  for select to authenticated using (
    driver_id = (select auth.uid())
    or exists (
      select 1 from public.bookings b
      where b.driver_id = driver_locations.driver_id
        and b.passenger_id = (select auth.uid())
        and b.status in ('DRIVER_ASSIGNED', 'DRIVER_ARRIVING', 'DRIVER_ARRIVED', 'TRIP_STARTED')
    )
  );
create policy "driver_location_insert_self" on public.driver_locations
  for insert to authenticated with check (
    driver_id = (select auth.uid())
    and exists (
      select 1 from public.driver_profiles d
      where d.user_id = (select auth.uid())
        and d.review_status = 'APPROVED'
        and d.is_online = true
    )
  );
create policy "driver_location_update_self" on public.driver_locations
  for update to authenticated using (driver_id = (select auth.uid()))
  with check (
    driver_id = (select auth.uid())
    and exists (
      select 1 from public.driver_profiles d
      where d.user_id = (select auth.uid())
        and d.review_status = 'APPROVED'
        and d.is_online = true
    )
  );

create policy "trip_events_read_participants" on public.trip_events
  for select to authenticated using (
    exists (
      select 1 from public.bookings b
      where b.id = trip_events.booking_id
        and (b.passenger_id = (select auth.uid()) or b.driver_id = (select auth.uid()))
    )
  );

create policy "payment_read_passenger" on public.payments
  for select to authenticated using (passenger_id = (select auth.uid()));

-- Do not grant authenticated clients UPDATE on bookings, INSERT on trip_events,
-- or any write access to payments. Server-side trusted functions must validate
-- every booking state transition and perform atomic driver assignment.


-- Atomic dispatch primitive. Callable only by the trusted service role.
-- The driver row lock plus active-trip check prevents one driver receiving
-- simultaneous active trips from concurrent dispatch workers.
create or replace function public.assign_driver_to_booking(
  p_booking_id uuid,
  p_driver_id uuid
)
returns public.bookings
language plpgsql
security invoker
set search_path = ''
as $$
declare
  v_booking public.bookings%rowtype;
  v_driver public.driver_profiles%rowtype;
begin
  select * into v_booking
  from public.bookings
  where id = p_booking_id
  for update;

  if not found or v_booking.status <> 'SEARCHING' or v_booking.driver_id is not null then
    raise exception 'Booking is not available for assignment';
  end if;

  select * into v_driver
  from public.driver_profiles
  where user_id = p_driver_id
  for update;

  if not found or v_driver.review_status <> 'APPROVED' or not v_driver.is_online then
    raise exception 'Driver is not eligible for assignment';
  end if;

  if exists (
    select 1
    from public.bookings b
    where b.driver_id = p_driver_id
      and b.status in ('DRIVER_ASSIGNED', 'DRIVER_ARRIVING', 'DRIVER_ARRIVED', 'TRIP_STARTED')
  ) then
    raise exception 'Driver already has an active trip';
  end if;

  update public.bookings
  set driver_id = p_driver_id,
      status = 'DRIVER_ASSIGNED',
      assigned_at = now(),
      updated_at = now()
  where id = p_booking_id
  returning * into v_booking;

  insert into public.trip_events (booking_id, actor_id, event_type, details)
  values (p_booking_id, null, 'DRIVER_ASSIGNED', jsonb_build_object('driver_id', p_driver_id));

  return v_booking;
end;
$$;

revoke all on function public.assign_driver_to_booking(uuid, uuid) from public, anon, authenticated;
grant execute on function public.assign_driver_to_booking(uuid, uuid) to service_role;


-- Admin access is allow-listed explicitly; creating an Auth account alone does
-- not grant operational privileges. Insert an admin row only from a trusted
-- SQL editor/service-role workflow after verifying the person's identity.
create table public.admin_users (
  user_id uuid primary key references auth.users(id) on delete cascade,
  role text not null default 'operator' check (role in ('owner', 'admin', 'operator', 'support')),
  created_at timestamptz not null default now()
);

alter table public.admin_users enable row level security;
revoke all on public.admin_users from anon, authenticated;
grant select on public.admin_users to authenticated;
grant all on public.admin_users to service_role;

create policy "admin_user_read_self" on public.admin_users
  for select to authenticated using (user_id = (select auth.uid()));

create schema if not exists private;
revoke all on schema private from public, anon;
grant usage on schema private to authenticated, service_role;

create or replace function private.is_admin()
returns boolean
language sql
stable
security definer
set search_path = ''
as $
  select exists (
    select 1 from public.admin_users a
    where a.user_id = (select auth.uid())
  );
$;

revoke all on function private.is_admin() from public, anon;
grant execute on function private.is_admin() to authenticated, service_role;

-- Admins can read operational data through the authenticated dashboard.
-- All privileged writes remain behind authenticated Edge Functions.
create policy "admin_read_profiles" on public.profiles
  for select to authenticated using ((select private.is_admin()));
create policy "admin_read_driver_profiles" on public.driver_profiles
  for select to authenticated using ((select private.is_admin()));
create policy "admin_read_vehicles" on public.vehicles
  for select to authenticated using ((select private.is_admin()));
create policy "admin_read_bookings" on public.bookings
  for select to authenticated using ((select private.is_admin()));
create policy "admin_read_locations" on public.driver_locations
  for select to authenticated using ((select private.is_admin()));
create policy "admin_read_trip_events" on public.trip_events
  for select to authenticated using ((select private.is_admin()));
create policy "admin_read_payments" on public.payments
  for select to authenticated using ((select private.is_admin()));


-- Enable Supabase Realtime for the admin's operational feed (idempotent).
do $$
begin
  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime'
      and schemaname = 'public'
      and tablename = 'bookings'
  ) then
    alter publication supabase_realtime add table public.bookings;
  end if;

  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime'
      and schemaname = 'public'
      and tablename = 'driver_profiles'
  ) then
    alter publication supabase_realtime add table public.driver_profiles;
  end if;
end $$;


-- Advance a driver's assigned trip and append its audit event atomically.
-- The Edge Function verifies the caller's Supabase access token first, then
-- passes that verified user id here. This RPC is service-role only.
create or replace function public.advance_driver_booking(
  p_booking_id uuid,
  p_driver_id uuid,
  p_next_status public.booking_status
)
returns public.bookings
language plpgsql
security invoker
set search_path = ''
as $$
declare
  v_booking public.bookings%rowtype;
  v_driver public.driver_profiles%rowtype;
  v_allowed boolean := false;
  v_previous_status text;
begin
  select * into v_booking
  from public.bookings
  where id = p_booking_id
  for update;

  if not found then
    raise exception 'Booking not found';
  end if;

  if v_booking.driver_id is distinct from p_driver_id then
    raise exception 'Booking is not assigned to this driver';
  end if;

  select * into v_driver
  from public.driver_profiles
  where user_id = p_driver_id;

  if not found or v_driver.review_status <> 'APPROVED' then
    raise exception 'Approved driver account required';
  end if;

  v_allowed :=
    (v_booking.status = 'DRIVER_ASSIGNED' and p_next_status = 'DRIVER_ARRIVING')
    or (v_booking.status = 'DRIVER_ARRIVING' and p_next_status = 'DRIVER_ARRIVED')
    or (v_booking.status = 'DRIVER_ARRIVED' and p_next_status = 'TRIP_STARTED')
    or (v_booking.status = 'TRIP_STARTED' and p_next_status = 'TRIP_COMPLETED');

  if not v_allowed then
    raise exception 'Invalid trip status transition';
  end if;

  v_previous_status := v_booking.status::text;

  update public.bookings
  set status = p_next_status,
      trip_started_at = case when p_next_status = 'TRIP_STARTED' then now() else trip_started_at end,
      trip_completed_at = case when p_next_status = 'TRIP_COMPLETED' then now() else trip_completed_at end,
      updated_at = now()
  where id = p_booking_id
  returning * into v_booking;

  insert into public.trip_events (booking_id, actor_id, event_type, details)
  values (
    p_booking_id,
    p_driver_id,
    p_next_status::text,
    jsonb_build_object('previous_status', v_previous_status)
  );

  return v_booking;
end;
$$;

revoke all on function public.advance_driver_booking(uuid, uuid, public.booking_status) from public, anon, authenticated;
grant execute on function public.advance_driver_booking(uuid, uuid, public.booking_status) to service_role;


-- Availability changes are serialized with driver assignment by locking the
-- driver profile row. Going offline is rejected while an active trip exists.
create or replace function public.set_driver_availability(
  p_driver_id uuid,
  p_is_online boolean
)
returns public.driver_profiles
language plpgsql
security invoker
set search_path = ''
as $$
declare
  v_driver public.driver_profiles%rowtype;
begin
  select * into v_driver
  from public.driver_profiles
  where user_id = p_driver_id
  for update;

  if not found then
    raise exception 'Driver application not found';
  end if;

  if v_driver.review_status <> 'APPROVED' then
    raise exception 'Only approved drivers can change availability';
  end if;

  if not p_is_online and exists (
    select 1 from public.bookings b
    where b.driver_id = p_driver_id
      and b.status in ('DRIVER_ASSIGNED', 'DRIVER_ARRIVING', 'DRIVER_ARRIVED', 'TRIP_STARTED')
  ) then
    raise exception 'Complete or resolve the active trip before going offline';
  end if;

  update public.driver_profiles
  set is_online = p_is_online,
      updated_at = now()
  where user_id = p_driver_id
  returning * into v_driver;

  if not p_is_online then
    delete from public.driver_locations where driver_id = p_driver_id;
  end if;

  return v_driver;
end;
$$;

revoke all on function public.set_driver_availability(uuid, boolean) from public, anon, authenticated;
grant execute on function public.set_driver_availability(uuid, boolean) to service_role;


-- Passenger cancellation and its audit event commit atomically. The booking
-- row lock serializes cancellation against driver assignment and trip progress.
create or replace function public.cancel_passenger_booking(
  p_booking_id uuid,
  p_passenger_id uuid
)
returns public.bookings
language plpgsql
security invoker
set search_path = ''
as $$
declare
  v_booking public.bookings%rowtype;
  v_previous_status text;
begin
  select * into v_booking
  from public.bookings
  where id = p_booking_id
  for update;

  if not found then
    raise exception 'Booking not found';
  end if;

  if v_booking.passenger_id is distinct from p_passenger_id then
    raise exception 'Booking does not belong to this passenger';
  end if;

  if v_booking.status not in ('SEARCHING', 'DRIVER_ASSIGNED', 'DRIVER_ARRIVING') then
    raise exception 'Booking can no longer be cancelled';
  end if;

  v_previous_status := v_booking.status::text;

  update public.bookings
  set status = 'CANCELLED',
      cancelled_at = now(),
      updated_at = now()
  where id = p_booking_id
  returning * into v_booking;

  insert into public.trip_events (booking_id, actor_id, event_type, details)
  values (
    p_booking_id,
    p_passenger_id,
    'CANCELLED',
    jsonb_build_object('previous_status', v_previous_status)
  );

  return v_booking;
end;
$$;

revoke all on function public.cancel_passenger_booking(uuid, uuid) from public, anon, authenticated;
grant execute on function public.cancel_passenger_booking(uuid, uuid) to service_role;


-- Create the booking request and its first audit event atomically.
create or replace function public.create_passenger_booking(
  p_passenger_id uuid,
  p_pickup_label text,
  p_pickup_lat double precision,
  p_pickup_lng double precision,
  p_destination_label text,
  p_destination_lat double precision,
  p_destination_lng double precision
)
returns public.bookings
language plpgsql
security invoker
set search_path = ''
as $$
declare
  v_booking public.bookings%rowtype;
begin
  if p_pickup_label is null or length(btrim(p_pickup_label)) = 0
     or length(p_pickup_label) > 180
     or p_destination_label is null or length(btrim(p_destination_label)) = 0
     or length(p_destination_label) > 180 then
    raise exception 'Valid pickup and destination labels are required';
  end if;

  insert into public.bookings (
    passenger_id, pickup_label, pickup_lat, pickup_lng,
    destination_label, destination_lat, destination_lng, status
  ) values (
    p_passenger_id, btrim(p_pickup_label), p_pickup_lat, p_pickup_lng,
    btrim(p_destination_label), p_destination_lat, p_destination_lng, 'SEARCHING'
  )
  returning * into v_booking;

  insert into public.trip_events (booking_id, actor_id, event_type, details)
  values (v_booking.id, p_passenger_id, 'BOOKING_REQUESTED', '{}'::jsonb);

  return v_booking;
end;
$$;

revoke all on function public.create_passenger_booking(uuid, text, double precision, double precision, text, double precision, double precision) from public, anon, authenticated;
grant execute on function public.create_passenger_booking(uuid, text, double precision, double precision, text, double precision, double precision) to service_role;


-- Mark a booking unmatched and record that outcome under the same row lock.
create or replace function public.mark_booking_no_driver_found(p_booking_id uuid)
returns public.bookings
language plpgsql
security invoker
set search_path = ''
as $$
declare
  v_booking public.bookings%rowtype;
begin
  select * into v_booking
  from public.bookings
  where id = p_booking_id
  for update;

  if not found then
    raise exception 'Booking not found';
  end if;

  if v_booking.status <> 'SEARCHING' then
    return v_booking;
  end if;

  update public.bookings
  set status = 'NO_DRIVER_FOUND', updated_at = now()
  where id = p_booking_id
  returning * into v_booking;

  insert into public.trip_events (booking_id, actor_id, event_type, details)
  values (p_booking_id, null, 'NO_DRIVER_FOUND', '{}'::jsonb);

  return v_booking;
end;
$$;

revoke all on function public.mark_booking_no_driver_found(uuid) from public, anon, authenticated;
grant execute on function public.mark_booking_no_driver_found(uuid) to service_role;


-- Serialize GPS writes with online/offline changes. This prevents a location
-- ping racing an offline transition and recreating a stale driver location.
create or replace function public.upsert_driver_location(
  p_driver_id uuid,
  p_latitude double precision,
  p_longitude double precision,
  p_heading_degrees real default null,
  p_accuracy_meters real default null
)
returns public.driver_locations
language plpgsql
security invoker
set search_path = ''
as $$
declare
  v_driver public.driver_profiles%rowtype;
  v_location public.driver_locations%rowtype;
begin
  if p_latitude is null or p_latitude not between -90 and 90
     or p_longitude is null or p_longitude not between -180 and 180
     or (p_heading_degrees is not null and p_heading_degrees not between 0 and 360)
     or (p_accuracy_meters is not null and p_accuracy_meters < 0) then
    raise exception 'Invalid driver location values';
  end if;

  select * into v_driver
  from public.driver_profiles
  where user_id = p_driver_id
  for update;

  if not found then
    raise exception 'Driver application not found';
  end if;

  if v_driver.review_status <> 'APPROVED' or not v_driver.is_online then
    raise exception 'Approved and online driver account required';
  end if;

  insert into public.driver_locations (
    driver_id, latitude, longitude, heading_degrees, accuracy_meters, recorded_at
  ) values (
    p_driver_id, p_latitude, p_longitude, p_heading_degrees, p_accuracy_meters, now()
  )
  on conflict (driver_id) do update
  set latitude = excluded.latitude,
      longitude = excluded.longitude,
      heading_degrees = excluded.heading_degrees,
      accuracy_meters = excluded.accuracy_meters,
      recorded_at = excluded.recorded_at
  returning * into v_location;

  return v_location;
end;
$$;

revoke all on function public.upsert_driver_location(uuid, double precision, double precision, real, real) from public, anon, authenticated;
grant execute on function public.upsert_driver_location(uuid, double precision, double precision, real, real) to service_role;


-- Create an application profile whenever Supabase Auth creates a user.
create or replace function public.handle_new_auth_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into public.profiles (id, phone_e164)
  values (new.id, new.phone)
  on conflict (id) do nothing;
  return new;
end;
$$;

revoke all on function public.handle_new_auth_user() from public, anon, authenticated;

drop trigger if exists on_auth_user_created_profile on auth.users;
create trigger on_auth_user_created_profile
after insert on auth.users
for each row execute function public.handle_new_auth_user();
