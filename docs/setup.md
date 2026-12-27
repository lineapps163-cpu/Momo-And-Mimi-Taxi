# Local Development Setup

## Prerequisites
- Git
- JDK 17
- Android SDK Platform 35 and Android Build Tools 35
- Gradle 8.9
- Node.js 22 or later and npm
- A Supabase project (only when backend integration begins)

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

The current admin screen is a UI scaffold. Supabase authentication and live data are not wired up yet. Leave the environment values blank until a project is created and configured.

## Database
Review `backend/supabase/schema.sql` before applying it to a new Supabase project. It is a baseline schema, not a deployed database or a versioned Supabase migration yet. Use a Supabase CLI-created migration for production rollout and run database security tests before launch.

## Required external setup before real rides
- Supabase project URL and publishable/anon client key
- Server-side secret key stored only in a trusted server/Edge Function environment
- Google Maps Platform project and restricted API keys
- Firebase project for push notifications
- SMS/phone authentication provider and verified sender configuration
- Privacy policy, terms, customer support and driver verification process

Do not commit credentials, private keys, signing keys, real driver documents, or production customer data.


## Admin Console
See [Admin Console Setup](admin-console.md) for Supabase email/password access, admin allow-list bootstrap, and Edge Function deployment.

