# Supabase Backend

This directory contains the baseline PostgreSQL schema and Edge Functions for the ride-hailing workflow.

## Included
- `migrations/20261227000000_initial_schema.sql`: versioned initial migration for a new Supabase project. `schema.sql` is retained as a readable bootstrap/reference copy; keep both synchronized when changing the initial schema.
- `functions/create-booking`: validates the signed-in passenger, creates a booking request, and attempts nearest-driver dispatch using fresh GPS locations within an 8 km radius.
- `functions/cancel-booking`: lets a passenger cancel an eligible booking.
- `functions/set-driver-availability`: lets an approved driver go online/offline.
- `functions/update-driver-location`: accepts validated GPS updates only from approved, online drivers.
- `functions/driver-transition`: validates driver trip status transitions.
- `functions/admin-update-driver-status`: verifies the admin allow-list before approving, rejecting, or suspending a driver.

## Security model
- Public/anonymous table access is revoked.
- Data API grants are explicit.
- RLS is enabled on all public tables.
- Driver approval, booking assignment, booking status, fare fields, and payment writes are server-managed.
- The atomic `assign_driver_to_booking`, `advance_driver_booking`, `set_driver_availability`, and `cancel_passenger_booking` database functions are callable only by `service_role`.
- Passenger cancellation locks the booking and commits the status change with its audit event in one transaction.
- Booking creation writes the request and `BOOKING_REQUESTED` event atomically; unmatched dispatch writes `NO_DRIVER_FOUND` with its event atomically.
- Driver GPS writes lock the driver profile and verify approved/online status in the same transaction as the location upsert, serialized against going offline.
- Driver availability updates lock the driver row and reject going offline during an active trip, serialized against driver assignment.
- `advance_driver_booking` locks the booking row and commits the trip status change together with its audit event, preventing a successful status update from being left without its corresponding event.
- Never expose the Supabase service-role/secret key to Android or browser clients.

## Setup
1. Create a Supabase project and install the Supabase CLI.
2. From `backend/supabase`, run `supabase login`, then `supabase link --project-ref YOUR_PROJECT_REF`.
3. Review `migrations/20261227000000_initial_schema.sql` carefully; it is intended only for a new/empty project. Back up and inspect any existing database before applying migrations.
4. Apply the committed migration with `supabase db push` from `backend/supabase`.
5. Configure Edge Function secrets in the Supabase project:
   - `SUPABASE_URL`
   - `SUPABASE_ANON_KEY`
   - `SUPABASE_SERVICE_ROLE_KEY`
   - `APP_ALLOWED_ORIGIN` (the exact trusted web origin; mobile native clients do not rely on browser CORS)
5. Deploy each Edge Function using the Supabase CLI and run authenticated integration tests.

## Important limitations
- No Supabase project is connected or deployed from this repository yet.
- Booking creation now attempts nearby-driver dispatch using fresh location pings and the atomic assignment primitive. A scheduled retry/dispatch worker and push notifications are still needed when no driver is immediately available.
- The 8 km matching radius is a starter default and must become an admin-managed, service-zone-aware setting before a real launch.
- Route-based fare calculation, ETA, maps, and realtime passenger/driver trip screens are not yet integrated.
- Phone OTP provider configuration, private driver-document storage policies, payment reconciliation, and admin authorization are not yet complete.
