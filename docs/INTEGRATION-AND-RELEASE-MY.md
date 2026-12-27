# Momo & Mimi Taxi — Integration & Release Checklist

## Current status
- Unified Android app builds in GitHub Actions.
- Supabase project is active and the booking/driver Edge Functions are deployed.
- Phone OTP UI calls Supabase Auth, but live SMS delivery requires Phone Auth to be enabled and an SMS provider configured in Supabase.
- Google Maps SDK and FCM client require the project-specific credentials described below.
- CI's release APK is unsigned until a private Android signing key is configured.
- Physical-device testing must be performed on actual Android phones; CI cannot verify GPS, SMS reception, push delivery, battery behavior, or map rendering on a handset.

## 1. SMS OTP
1. Open Supabase Dashboard → Authentication → Providers → Phone.
2. Enable Phone sign-in and configure the SMS provider supported by the project.
3. Configure the provider's sender/template and rate limits in the provider/Supabase settings.
4. Test with an authorized phone number in international E.164 format (Myanmar example: +959…).
5. Never commit provider secrets or paste them into chat. Use the provider/Supabase secret fields.

Dashboard: https://supabase.com/dashboard/project/chthljozyemosoqyshpr/auth/providers

## 2. Google Maps
1. Create/select a Google Cloud project and enable Maps SDK for Android.
2. Create an Android Maps API key.
3. Restrict the key to application ID `com.momoandmimi.taxi` and the SHA-1 certificate fingerprints for the builds that will use it.
4. Add the key as a GitHub Actions repository secret named `MAPS_API_KEY`, or a local Gradle property `MAPS_API_KEY`.
5. Add billing and quotas as required by Google Maps Platform.
6. Verify the map renders on a physical device. A missing key intentionally leaves the app's clearly-labelled preview instead of pretending live maps are active.

Google setup: https://developers.google.com/maps/documentation/android-sdk/get-api-key

## 3. Firebase Cloud Messaging
1. Create/select a Firebase project.
2. Add an Android app with package ID `com.momoandmimi.taxi`.
3. Download `google-services.json` and place it at `apps/taxi-android/google-services.json` (do not commit it).
4. Configure GitHub Actions to provide this file securely for builds, or add it locally.
5. Add Firebase Admin service-account credentials to Supabase Edge Function secrets before enabling server-to-device delivery. Do not commit service-account JSON.
6. Install the app on a device with Google Play services, grant notification permission, sign in, and test foreground/background notifications.

Firebase setup: https://firebase.google.com/docs/cloud-messaging/android/get-started

## 4. Physical-device test plan
- Install the debug APK on at least one passenger phone and one driver phone.
- Verify SMS send, receive, OTP verification, wrong/expired OTP handling.
- Verify pickup/destination geocoding and Maps rendering.
- Verify location permission prompts, GPS updates, driver Online/Offline, and location foreground notification.
- Verify passenger booking, driver request receipt, accept, arrive, start, complete, cancel and no-driver cases.
- Verify push notifications while app is foregrounded, backgrounded and closed.
- Test Android 11+ notification/location permissions and battery-optimization behavior.
- Record Android version, device model, test date, and pass/fail for each case.

## 5. Signed release APK
CI produces an unsigned release APK for verification. To distribute a production APK, create and safely retain an Android upload/release keystore and configure these GitHub Actions secrets:
- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`
- `ANDROID_STORE_PASSWORD`

Keep the keystore and passwords private and backed up securely. Never commit them. The same signing key must be retained for future app updates.
