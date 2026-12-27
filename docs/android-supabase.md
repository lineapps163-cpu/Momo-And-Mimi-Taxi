# Android Supabase configuration

Passenger and Driver Android modules include a small Supabase client for SMS OTP authentication and authenticated Edge Function requests.

## Configure local builds

Set `SUPABASE_URL` and `SUPABASE_ANON_KEY` as Gradle project properties or environment variables. Example local Gradle properties:

```properties
SUPABASE_URL=https://YOUR_PROJECT_REF.supabase.co
SUPABASE_ANON_KEY=YOUR_PUBLIC_ANON_KEY
```

Do not commit actual project values. The anon/publishable key is public client configuration, not a service credential; database access must remain protected by RLS and Edge Function authorization.

## Available API

- `SupabaseClient.sendPhoneOtp("+959...")`
- `SupabaseClient.verifyPhoneOtp("+959...", "123456")`
- `SupabaseClient.invokeFunction("create-booking", accessToken, payload)`

Enable Phone Auth and configure an SMS provider in Supabase. Phone numbers must use E.164 format.

## Security and current scope

- Never embed the Supabase service-role key in either Android app.
- Session tokens are returned to the caller but not persisted. Implement secure persistence/refresh and sign-out before production.
- This adds the networking foundation only; visible booking form, driver availability UI, background GPS and Realtime are not yet connected.
- A live Supabase project must be configured and deployed separately.
