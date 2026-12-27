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
- [x] Passenger and driver phone OTP sign-in screens and Supabase Auth client integration.
- [ ] Configure the production SMS provider and securely persist/refresh mobile auth sessions.
- [ ] Driver application form, vehicle details, and private document upload.
- [ ] Staff invitation, role management, and MFA enforcement.

## Phase 3 — Passenger experience
- [x] Passenger home, pickup/destination fields, vehicle selection UI.
- [x] Activity and profile navigation UI.
- [x] Passenger address geocoding and authenticated booking submission with atomic request/audit-event creation.
- [x] Passenger cancellation endpoint with atomic status update and audit event.
- [ ] Google Maps, GPS pickup pin, places autocomplete, route and ETA.
- [ ] Server-side fare calculation and booking confirmation UX.
- [ ] Realtime trip tracking and support workflow.

## Phase 4 — Driver experience
- [x] Driver dashboard, trips, earnings, and profile UI.
- [x] Approved-driver Online/Offline control with an atomic active-trip/offline guard.
- [x] Foreground driver GPS service and validated backend location endpoint (physical-device/battery testing pending).
- [x] Server-side trip status transition endpoint with atomic database update and audit event.
- [x] Nearby booking request feed, driver acceptance endpoint, and active trip progress controls.
- [ ] Driver phone onboarding and verification submission.
- [x] Android location permission flow and foreground GPS updates (real-device validation pending).
- [x] Incoming nearby trip requests and atomic accept flow (polling MVP).
- [ ] Decline/offer expiry timer, push notifications, navigation hand-off, and earnings detail.

## Phase 5 — Booking and operations backend
- [x] Atomic driver assignment database function.
- [x] Nearby request discovery using fresh GPS pings (starter 8 km radius); driver explicitly accepts before atomic assignment.
- [ ] Request expiry/retry worker and atomic `NO_DRIVER_FOUND` handling after a defined wait window.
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
The repository is an active development scaffold, not a production ride-hailing service. Do not accept real rides until authentication, access control, fare calculation, maps, driver GPS, dispatch expiry/retries, push notifications, cancellation handling, and end-to-end trip flows have been deployed and tested. Debug APK generation must pass CI first; signed release APK/AAB files require a protected signing key and separate release verification.
