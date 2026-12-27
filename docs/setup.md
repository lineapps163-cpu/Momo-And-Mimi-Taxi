# Local Development Setup

## Prerequisites
- Git
- JDK 17
- Android SDK Platform 35 and Android Build Tools 35
- Gradle 8.9
- Node.js 22 or later and npm
- A Supabase project (required for live OTP, booking and driver request flows)

## Android apps
From the repository root:

```bash
gradle :apps:passenger-android:assembleDebug
gradle :apps:driver-android:assembleDebug
```

Debug APK outputs are written under each app's `build/outputs/apk/debug/` directory. These are development builds, not signed production releases.

## Admin dashboard
From `apps/admin-web`:

```bash
cp .env.example .env.local
npm install
npm run dev
```

The admin dashboard uses Supabase authentication and live operational data. Configure its environment values only after creating a Supabase project and allow-listed admin account.

## Database
The initial versioned migration is `backend/supabase/migrations/20261227000000_initial_schema.sql`. It is intended only for a new/empty Supabase project; review it and back up/inspect any existing database before applying it. From `backend/supabase`, run `supabase login`, `supabase link --project-ref YOUR_PROJECT_REF`, then `supabase db push`. The adjacent `schema.sql` is a readable bootstrap/reference copy and must be kept synchronized with the migration when the baseline schema changes. This repository migration has not been applied to a live project; run database security and authenticated integration tests before launch.

## Required external setup before real rides
- Supabase project URL and publishable/anon client key
- Server-side secret key stored only in a trusted server/Edge Function environment
- Google Maps Platform project and restricted API keys (for map tiles, places autocomplete, route and navigation; address geocoding currently uses Android Geocoder)
- Firebase project for push notifications
- SMS/phone authentication provider and verified sender configuration
- Deploy the booking, cancellation, driver availability/location, driver request/acceptance, passenger booking status and driver transition Edge Functions
- Privacy policy, terms, customer support and driver verification process

Do not commit credentials, private keys, signing keys, real driver documents, or production customer data.


## Admin Console
See [Admin Console Setup](admin-console.md) for Supabase email/password access, admin allow-list bootstrap, and Edge Function deployment.

