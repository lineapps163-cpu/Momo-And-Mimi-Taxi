# Supabase Backend

This directory contains the baseline PostgreSQL schema and Edge Functions for the ride-hailing workflow.

## Included
- `schema.sql`: profiles, driver applications, vehicles, service zones, fare rules, bookings, driver locations, trip events, and cash payment records.
- `functions/create-booking`: validates the signed-in passenger and creates a booking request.
- `functions/cancel-booking`: lets a passenger cancel an eligible booking.
- `functions/set-driver-availability`: lets an approved driver go online/offline.
- `functions/driver-transition`: validates driver trip status transitions.

## Security model
- Public/anonymous table access is revoked.
- Data API grants are explicit.
- RLS is enabled on all public tables.
- Driver approval, booking assignment, booking status, fare fields, and payment writes are server-managed.
- The atomic `assign_driver_to_booking` database function is callable only by `service_role`.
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
- Booking creation currently records a request; it does not yet calculate a route fare, find nearby drivers, or dispatch a driver automatically.
- The atomic assignment primitive is present, but a dispatch worker and realtime notification flow still need implementation.
- Phone OTP provider configuration, private driver-document storage policies, payment reconciliation, and admin authorization are not yet complete.
