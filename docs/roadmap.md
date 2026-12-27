# Development Roadmap

## Phase 1 — Repository foundation
- Establish app and backend workspace structure.
- Document environment setup and security rules.
- Add CI checks for formatting, tests, and build validation.

## Phase 2 — Identity and onboarding
- Passenger phone sign-in and profile.
- Driver application, vehicle details, and document review workflow.
- Admin roles and protected dashboard access.

## Phase 3 — Passenger experience
- Pickup and destination selection.
- Fare estimate and booking confirmation.
- Booking status, trip history, cancellation, and support entry point.

## Phase 4 — Driver experience
- Driver availability controls.
- Incoming trip requests and accept/decline.
- Navigation hand-off, trip status controls, and earnings summary.

## Phase 5 — Booking and operations backend
- Server-side fare calculation.
- Atomic driver assignment and booking state validation.
- Realtime trip updates and push notifications.
- Admin service-zone, fare-rule, driver, and booking management.

## Phase 6 — Payments and launch readiness
- Cash collection workflow first.
- Evaluate local payment providers only after eligibility and integration requirements are confirmed.
- Privacy policy, terms, support process, monitoring, and release signing.
- Test on multiple real Android devices and unstable mobile networks.

## Release gate
No production launch until authentication, access control, booking concurrency, location permissions, notifications, cancellation handling, and end-to-end trip flows have been tested. APK/AAB files must be built and verified separately; this repository setup does not yet produce a release binary.
