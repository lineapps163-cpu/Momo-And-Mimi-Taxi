# Admin Console Setup

The Admin Console is a responsive Next.js dashboard. It supports Supabase email/password sign-in, an explicit admin allow-list, read-only operational data, Realtime refresh for bookings and driver profiles, and a server-side driver approval action.

## 1. Configure the web app

Copy `apps/admin-web/.env.example` to `.env.local` and set:

- `NEXT_PUBLIC_SUPABASE_URL`
- `NEXT_PUBLIC_SUPABASE_ANON_KEY` (or the project's compatible publishable/anon client key)

These are browser client values. Never expose a service-role or secret key through a `NEXT_PUBLIC_*` variable.

## 2. Create the first admin

1. Create a trusted admin account in Supabase Authentication > Users.
2. Open the SQL Editor.
3. Copy `backend/supabase/admin-bootstrap.sql`, replace the example email with the exact Auth user's email, and run it.
4. Sign in to the Admin Console with that account.

An Auth account alone does not grant admin access. The `admin_users` allow-list is required. Roles `owner`, `admin`, and `operator` can approve/reject/suspend drivers through the server function. `support` is read-only.

## 3. Apply the database and deploy functions

Review and run `backend/supabase/schema.sql` in the SQL Editor of a new/empty Supabase project. Do not run it against a project that already has these tables.

Then deploy the Edge Functions from the backend directory:

```bash
cd backend/supabase
supabase link --project-ref YOUR_PROJECT_REF
supabase functions deploy admin-update-driver-status
supabase functions deploy create-booking
supabase functions deploy cancel-booking
supabase functions deploy set-driver-availability
supabase functions deploy driver-transition
supabase functions deploy update-driver-location
```

The current schema is a bootstrap SQL file, not yet a versioned migration. Do not run `supabase db push` until the schema has been converted into the project's migration history.

Set function secrets in the Supabase project:
- `APP_ALLOWED_ORIGIN`: exact deployed admin website origin, e.g. `https://admin.example.com`
- Supabase function runtime values `SUPABASE_URL`, `SUPABASE_ANON_KEY`, and `SUPABASE_SERVICE_ROLE_KEY` as required by the deployment environment. The service-role key must remain server-side.

## Current working scope

- Admin login and allow-list verification.
- Booking and driver list reads protected by RLS.
- Realtime refresh for booking and driver profile changes, once the tables are enabled in the `supabase_realtime` publication.
- Driver approval, rejection, and suspension through a server-side allow-listed endpoint.

## Not yet included

- Passenger profile detail screens and privacy-scoped support workflows.
- Fare-rule editing, service-zone editing, refunds, and payment reconciliation.
- Admin audit log UI, staff invitations, MFA enforcement, and role-management UI.
- Production hosting, domain, and monitoring configuration.

Do not use the dashboard with real customer data until the database policies, deployment secrets, admin identity, and operational procedures have been reviewed.
