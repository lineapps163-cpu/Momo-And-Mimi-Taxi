# Momo And Mimi Taxi — Architecture

## Product scope
A Myanmar-focused ride-hailing platform with three products:
- Passenger Android app
- Driver Android app
- Admin web dashboard

The first release is planned around cash payments, phone-based accounts, service zones, trip booking, driver assignment, live trip status, ratings, and admin operations. Digital payment integrations are a later phase and must be confirmed against provider availability and business eligibility.

## Proposed technology
- Android: Kotlin, Jetpack Compose, Android location APIs
- Admin web: Next.js and TypeScript
- Backend: Supabase Auth and PostgreSQL
- Realtime: Supabase Realtime for booking and driver status updates
- Push notifications: Firebase Cloud Messaging
- Maps: Google Maps Platform, subject to API key and billing setup
- Source control and CI: GitHub

## High-level flow
1. Passenger requests a ride and selects pickup/drop-off.
2. Backend validates the request and calculates an estimated fare using server-side fare rules.
3. Eligible drivers are notified.
4. A database transaction assigns one driver to the booking, preventing double assignment.
5. Passenger and driver receive status changes through realtime updates and push notifications.
6. Trip completion and cash collection are recorded; admin can review the trip and resolve support cases.

## Security principles
- Never commit API keys, service-role keys, signing keys, or credentials.
- Keep privileged backend secrets on trusted server-side services only.
- Enable Row Level Security on every exposed user-data table.
- Authorize access by role and record ownership; a signed-in session alone is not sufficient.
- Driver location should be visible only to authorized operational flows and only as long as needed.
- Validate fare, booking transitions, and driver assignment on the server, not in the Android client.
- Keep an audit trail for sensitive admin actions.

## Initial domain areas
Profiles, driver applications, vehicles, driver documents, driver availability/location, fare rules, service zones, bookings, trip events, payments, commissions, ratings, notifications, support tickets, and admin audit logs.

## Important implementation notes
This document describes the planned architecture, not a deployed backend. Real maps, SMS/phone verification, push delivery, and payment services require project credentials and provider setup. Local development and device testing are required before release.
