# Momo & Mimi Taxi

Myanmar-focused ride-hailing platform workspace containing a Passenger Android app, Driver Android app, Admin web dashboard, and Supabase backend foundation.

## Repository status

**Early development scaffold — not production-ready.**

Implemented in this repository:
- Android multi-app Gradle workspace with initial Passenger and Driver Compose screens.
- Responsive Next.js Admin Console with Supabase sign-in, admin allow-list checks, operational data reads, Realtime refresh, and driver review actions.
- Initial PostgreSQL schema with Row Level Security policies and explicit Data API grants.
- Architecture, roadmap, setup, and security documentation.
- GitHub Actions workflow for initial build checks.

Not yet implemented or connected:
- Real phone authentication / OTP
- Live Google Maps and GPS
- Backend booking creation and atomic driver assignment
- Driver approval and document upload workflow
- Realtime trip updates and push notifications
- Full admin workflows for fare/service-zone management, staff roles, and audit history
- Payment processing beyond the planned cash-first workflow
- Production privacy, legal, monitoring, and release setup

## Workspace

- `apps/passenger-android` — Passenger Android app (Kotlin + Jetpack Compose)
- `apps/driver-android` — Driver Android app (Kotlin + Jetpack Compose)
- `apps/admin-web` — Admin dashboard (Next.js + TypeScript)
- `backend/supabase/schema.sql` — baseline database schema; review before applying
- `docs/` — architecture, roadmap, setup, and security notes

## Development

See [docs/setup.md](docs/setup.md) for local setup instructions.

## Security

Never commit service-role keys, secret API keys, Android signing keys, passwords, or real user/driver data. Review [docs/security.md](docs/security.md) before connecting external services.

## Brand

**Momo & Mimi Taxi**  
*Your Journey, Our Happiness.*
