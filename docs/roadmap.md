# Development Roadmap

Legend: **Done** = implemented in source and at least build-checked where applicable; **In progress** = foundation exists but integration/testing remains; **Pending** = not implemented.

## Phase 1 — Repository foundation
- [x] Passenger and Driver Android Gradle modules.
- [x] Next.js Admin Console module.
- [x] Supabase schema, RLS, and explicit grants.
- [x] Versioned initial Supabase migration and documented CLI application workflow.
- [x] Security, setup, and deployment documentation.
- [x] GitHub Actions workflow for Admin and Android builds plus Supabase Edge Function type-checking.

## Phase 2 — Identity and onboarding
- [x] Admin email/password sign-in UI and admin allow-list check.
- [x] Server-side admin driver review endpoint.
- [ ] Passenger and driver phone OTP sign-in.
- [ ] Driver application form, vehicle details, and private document upload.
- [ ] Staff invitation, role management, and MFA enforcement.

## Phase 3 — Passenger experience
- [x] Passenger home, pickup/destination fields, vehicle selection UI.
- [x] Activity and profile navigation UI.
- [x] Authenticated booking creation endpoint with atomic request and audit-event creation.
- [x] Passenger cancellation endpoint with atomic status update and audit event.
- [ ] Google Maps, GPS pickup pin, places autocomplete, route and ETA.
- [ ] Server-side fare calculation and booking confirmation UX.
- [ ] Realtime trip tracking and support workflow.

## Phase 4 — Driver experience
- [x] Driver dashboard, trips, earnings, and profile UI.
- [x] Approved-driver availability endpoint with an atomic active-trip/offline guard.
- [x] Validated driver GPS location endpoint.
- [x] Server-side trip status transition endpoint with atomic database update and audit event.
- [ ] Driver phone onboarding and verification submission.
- [ ] Android location permission flow and background-safe GPS updates.
- [ ] Incoming trip offer, accept/decline timer, navigation hand-off, and earnings detail.

## Phase 5 — Booking and operations backend
- [x] Atomic driver assignment database function.
- [x] Nearest eligible driver matching using fresh location pings (starter 8 km radius).
- [x] Atomic `NO_DRIVER_FOUND` outcome and audit event.
- [x] Admin booking/driver reads and Realtime refresh wiring.
- [ ] Retry worker when no driver is immediately available.
- [ ] Admin-managed service zones and matching radius.
- [ ] Fare rules, route distance, surge policy, and server-side price calculation.
- [ ] Push notifications and complete realtime passenger/driver trip synchronization.
- [ ] Admin booking intervention, audit history, and support tools.

## Phase 6 — Payments and launch readiness
- [ ] Cash collection and reconciliation workflow.
- [ ] Evaluate local payment providers after eligibility and integration requirements are confirmed.
- [ ] Privacy policy, terms, support process, monitoring, and release signing.
- [ ] Test on multiple real Android devices and unstable mobile networks.

## Current release gate
The repository is an active development scaffold, not a production ride-hailing service. Do not accept real rides until authentication, access control, fare calculation, maps, driver GPS, dispatch retries, notifications, cancellation handling, and end-to-end trip flows have been deployed and tested. Debug APK generation must pass CI first; signed release APK/AAB files require a protected signing key and separate release verification.
