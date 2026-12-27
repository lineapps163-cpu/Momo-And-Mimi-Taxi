# Supabase Backend

This directory contains the baseline PostgreSQL schema and Edge Functions for the ride-hailing workflow.

## Included
- `schema.sql`: profiles, driver applications, vehicles, service zones, fare rules, bookings, driver locations, trip events, and cash payment records.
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
- The atomic `assign_driver_to_booking`, `advance_driver_booking`, and `set_driver_availability` database functions are callable only by `service_role`.
- Driver availability updates lock the driver row and reject going offline during an active trip, serialized against driver assignment.
- `advance_driver_booking` locks the booking row and commits the trip status change together with its audit event, preventing a successful status update from being left without its corresponding event.
- Never expose the Supabase service-role/secret key to Android or browser clients.

## Setup
1. Create a Supabase project.
2. Review `schema.sql` before applying it to a new/empty project.
3. For production history, generate and commit a proper Supabase CLI migration rather than treating this bootstrap SQL file as a migration.
4. Configure Edge Function secrets in the Supabase project:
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
