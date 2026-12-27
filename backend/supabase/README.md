# Supabase Backend

This directory contains the baseline PostgreSQL schema and Edge Functions for the ride-hailing workflow.

## Included
- `migrations/20261227000000_initial_schema.sql`: versioned initial migration for a new Supabase project. `schema.sql` is retained as a readable bootstrap/reference copy; keep both synchronized when changing the initial schema.
- `functions/create-booking`: validates the signed-in passenger and creates a booking request atomically; the request remains pending until a driver explicitly accepts it.
- `functions/get-driver-requests`: returns nearby pending requests within the starter 8 km radius for an approved, online driver with a fresh GPS ping, plus the driver's active trip.
- `functions/accept-driver-booking`: revalidates driver approval, Online status, fresh GPS, pickup distance and booking availability before atomic assignment.
- `functions/get-passenger-booking`: returns booking status only to its owning passenger.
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
- Booking creation writes the request and `BOOKING_REQUESTED` event atomically. A driver explicitly accepts through the service-role-only assignment RPC; the booking row lock prevents two drivers accepting the same request.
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
6. Deploy each Edge Function using the Supabase CLI and run authenticated integration tests.

## Important limitations
- No Supabase project is connected or deployed from this repository yet.
- Driver apps poll nearby requests while Online. The current starter flow requires the driver app to remain active; push notifications and a server-side dispatch/expiry worker are still needed for production reliability.
- The 8 km matching radius is a starter default and must become an admin-managed, service-zone-aware setting before a real launch.
- Passenger address lookup uses Android Geocoder; Google Maps visual navigation, places autocomplete, route-based fare calculation and ETA are not yet integrated. Passenger booking status and driver request lists currently poll the backend rather than using Realtime.
- Phone OTP provider configuration, private driver-document storage policies, payment reconciliation, and admin authorization are not yet complete.
