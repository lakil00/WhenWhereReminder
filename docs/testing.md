# Verification

Run `gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` after meaningful changes.

## Rule tests

Cover the four time/location combinations, duplicate prevention, completed and disabled reminders, expired windows, an already-inside device at window start, and modification with delivery state reset. Verify boundary instants, invalid input, stale location evidence, and stale events after mutation.

## Emulator

Use a Google Play system image and inject synthetic coordinates through Extended Controls. Install the APK using Android Studio or ADB. Exercise reminder and saved-location CRUD, relaunch persistence, permission denial and revocation, and notification tap and completion actions. Simulate entry before, during, and after a window and confirm repeated entry yields one alert.

## Physical device

Install the debug APK on a supported Google Play services phone with USB debugging enabled. Grant precise foreground location, background location, and notifications through the app and Android settings. Test real movement across the radius with the screen off and the app backgrounded. Test starting a window while already inside, creating a reminder while inside, process death without force-stop, reboot and unlock, and deleting or editing an armed reminder. Record expected and observed outcomes, Android version, permission state, and approximate delivery delay. Keep personal coordinates out of the repository.

## Android limitations

Force-stop can suppress scheduled work and callbacks until the app is manually reopened. Doze, unavailable fixes, disabled location services, background geofence batching, inexact alarm delivery, and manufacturer battery policies can delay or prevent delivery. A delayed check may fall outside the window. Physical-device acceptance is pending until these scenarios are observed.
