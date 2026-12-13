# Verification

Run `gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` after meaningful changes. With only the intended emulator connected, use `gradlew.bat :app:connectedDebugAndroidTest` for the Room and native notification tests. If a phone is also connected, target the emulator explicitly with `adb -s SERIAL`. The notification test grants the app notification permission if needed and removes its synthetic records afterward.

## Rule tests

Cover the four time/location combinations, duplicate prevention, completed and disabled reminders, expired windows, an already-inside device at window start, and modification with delivery state reset. Verify boundary instants, invalid input, stale location evidence, and stale events after mutation.

## Emulator

Use a Google Play system image and inject synthetic coordinates through Extended Controls. Install the APK using Android Studio or ADB. Exercise reminder and saved-location CRUD, relaunch persistence, permission denial and revocation, and notification tap and completion actions. Simulate entry before, during, and after a window and confirm repeated entry yields one alert.

## Historical Android 17 geofencing experiment

The commands and modes in this historical section describe the previous APK and are retained as evidence. Use a Google Play AVD. Keep precise location and notifications granted in each case. Run `EmulatorBackgroundTest` with the instrumentation argument `backgroundCase` set to `denied`, `granted`, or `window`. This test only runs when selected explicitly on an emulator. It deletes its test records after the observation.

- For `denied` and `granted`, start outside the 250 m test radius with `adb -s emulator-5554 emu geo fix 103.84 1.29`. Keep injecting the outside coordinate for at least 45 seconds before starting the test to age out the previous cached fix. When logcat shows `WWRBackgroundProbe: BACKGROUND_READY` and the launcher is the resumed activity, inject `103.83 1.29` repeatedly. Set background location to the corresponding value before starting each case.
- For `window`, grant background location and keep injecting `103.83 1.29` before and after the window starts. The test creates the reminder with a start 90 seconds in the future.
- Observe `BACKGROUND_RESULT` and, if applicable, `FOREGROUND_RESULT` in logcat. The test opens the app after a background timeout to determine whether foreground reconciliation posts the reminder. The screen stays on and the instrumented process remains alive.

On Android 17 with background location denied, the background entry condition produced no notification within 60 seconds. Reopening the app posted it about five seconds later. With background location granted, a repeat entry run produced no background notification within 180 seconds. Reopening the app posted it about five seconds later. The first granted entry run was excluded because the notification appeared before the app went to the background. With background location granted and the emulator continuously inside, the window-start case posted from the background approximately 71 seconds after the configured start. Broadcast history showed the geofence broadcast around the app reopen, approximately 184 seconds after the inside fix was first injected. It showed the window alarm broadcast about 66 seconds after the configured start, followed by notification delivery about five seconds later. A subsequent screen-off run used a seven-minute observation with background location granted. Registration succeeded before the launcher resumed. The emulator reported Dozing before entering the radius at 13:53:39. Evaluation started at 13:58:03, followed by a fused fix, an ENTER callback, and notification posting at 13:58:07, about 4 minutes 28 seconds after entry. The app remained in the background. Evaluation had already started when the ENTER callback arrived, so this run does not attribute the notification to the callback alone.

### Reboot recovery probe

Run `EmulatorBackgroundTest#prepareRestorationProbe` with `-e restorationProbe prepare` on the emulator. Use the emitted reminder ID to identify its notification tag. Reboot the emulator, unlock it to the launcher, and keep injecting the inside coordinate. Leave the app closed. Check the trace for registration, the window alarm, location availability, and posting. Run the same instrumented method with `-e restorationProbe cleanup` afterward.

Before enabling initial ENTER callbacks on registration, reboot recovery restored a geofence in about 31 seconds and delivered the window alarm about 30 seconds after the scheduled start. Both bounded fused location requests returned no fix, so the active reminder did not post a notification during the observation.

## Physical device

Install the debug APK on a supported Google Play services phone with USB debugging enabled. Grant precise location and notifications through the app and Android settings, then select Start monitoring. Test real movement across the radius with the screen off and the app backgrounded. Test starting a window while already inside, creating a reminder while inside, process death without force-stop, reboot and unlock, and deleting or editing an armed reminder. Record expected and observed outcomes, Android version, permission state, and approximate delivery delay. Keep personal coordinates out of the repository.

## Android limitations

Force-stop can suppress scheduled work and callbacks until the app is manually reopened. Doze, unavailable fixes, disabled location services, background geofence batching, inexact alarm delivery, and manufacturer battery policies can delay or prevent delivery. A delayed check may fall outside the window. The observed physical walking result is recorded below. Other device and operating-system scenarios require separate validation.

## Opt-in live-location check

Unlock the USB-connected phone and turn on location services. Run the commands below to compare two active reminders, one centered on the current fix and one far away. The test grants precise location and notifications if needed, starts the service from a visible activity, then stops it and removes its test records. Geofence crossing and background delivery are covered by the physical acceptance sequence.

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest
adb -d install -r app/build/outputs/apk/debug/app-debug.apk
adb -d install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -d shell am instrument -w -r -e liveLocation true -e class com.example.whenwherereminder.notification.LiveLocationTest com.example.whenwherereminder.test/androidx.test.runner.AndroidJUnitRunner
```

## Physical-device acceptance sequence

1. Install the debug APK and open the app. Create a saved location with a synthetic latitude and longitude, then create, edit, disable, re-enable, and complete a reminder. Relaunch the app and verify the records. Delete the reminder before deleting its saved location.
2. Grant notification access and precise location in the app, then select Start monitoring. Save a location using a current fix. Create a reminder for that location with the current time inside its window. Check the title, description, and location in the notification. Verify the tap opens the corresponding reminder and repeat with a second reminder to test the completion action.
3. Create a reminder targeting a place you can walk to safely. Enter it before the window and verify silence. Stay inside through the start with the screen off. Record if and when the notification arrives. Exit and re-enter to check duplicate suppression.
4. Repeat with entry during the window and outside the window. For reboot recovery, create a future reminder with monitoring enabled, reboot, unlock, and verify the resume prompt and persisted reminder. Resume monitoring from the app before testing entry.
5. Revoke precise location and notification access in turn and verify the app displays the relevant diagnostics. Restore the permissions after testing.

A window shorter than the system's alarm delay can pass without an evaluation. A reminder may be missed if the process dies after the app claims delivery in SQLite and before Android accepts the notification.

## Foreground monitoring acceptance

On the Android 17 Google Play emulator, both screen-off foreground-service probes passed with synthetic GPS, network, and fused provider input. The entry probe posted after an outside-to-inside move. The already-inside probe posted about one second after the configured window start. Both confirmed the ongoing notification was visible before backgrounding and its Stop monitoring action removed the notification. The standard emulator instrumented suite had five passing tests and three opt-in tests skipped, followed by the two explicit background probe runs.

Use the debug APK on a Google Play emulator. Grant precise location and notifications. Run `EmulatorBackgroundTest#observeBackgroundDelivery` with `-e backgroundCase entry` while feeding a synthetic outside coordinate. After the `BACKGROUND_READY` marker, turn off the display and inject a position inside the radius. For `-e backgroundCase window`, feed the inside coordinate throughout. Both probes require an ongoing service notification, a matching reminder alert, and successful service shutdown via the notification action.

On Android 17, rebooting after arming a future reminder produced the monitoring-resume notification while the launcher was still visible. This verifies the user-action recovery path and does not verify automatic restart or a subsequent physical arrival.

For reboot, run `EmulatorBackgroundTest#prepareRestorationProbe` with `-e restorationProbe prepare`. Reboot the emulator and unlock to the launcher without opening the app. Verify a monitoring-resume prompt and intact reminder state. If Android does not restart the service automatically, resume it from the visible app. Run `-e restorationProbe cleanup` afterward. An additional Android 17 run confirmed the running foreground service returned in a different process after a debug-UID process kill without force-stop. Revoking precise location removed the foreground service and its ongoing notification. Tapping Resume monitoring opened the prompt for precise access. Revoking notification permission in a separate armed run also removed the service and ongoing notification. Permissions were restored and the test reminder was removed afterward. The system's Active apps stop control remains a separate acceptance case.

The product owner reported that the physical Android 17 walking scenario passed: one reminder notification arrived approximately 20 seconds after entering the radius during the configured window. This is one real-world entry observation.

## Google Maps picker

Use an Android emulator with Google Play services, internet access, and a Maps SDK for Android key authorized for the debug application ID and signing certificate. Put the key in the root `secrets.properties` as `MAPS_API_KEY`. Confirm Git excludes the file with `git check-ignore secrets.properties`.

Install the debug app and instrumented test APKs on the emulator. Run `LocationMapPickerTest#selectsPinAndSavesRadius` with the instrumentation argument `-e liveMap true`. This test waits for the SDK's map-loaded callback, taps the map, changes the radius, and verifies the saved Room record. Also inspect visible tiles, pin and circle, and verify cancel preserves the edit draft. Validate on a physical phone only after emulator acceptance.

Version 0.2.0 installed and launched on a USB-connected Samsung SM-S948B. The product owner confirmed the map picker worked on the phone.

## Reminder conditions in v0.3.0

On the emulator, create a time-only reminder with location monitoring stopped. Check that it posts when due and that an overdue reminder posts when app reconciliation next runs. Temporarily disable notifications, let a reminder become due, then restore access and resume the app. Confirm that one alert arrives. Use synthetic fixes for location-only and OR, and confirm that an early OR location alert is not repeated when the clock condition later becomes due. Check that AND still requires an inside fix during its configured window. Install over v0.2.0 to exercise persisted data migration.

Run the standard instrumentation suite for automated overdue delivery and v1-to-v2 Room migration coverage. On the Android 17 emulator, eight tests passed in the regression suite with live Maps enabled and three opt-in tests were skipped. Separate screen-off probes passed for location-only, OR, and AND using synthetic fixes. The OR location alert preceded its scheduled time and was not replaced after the time became due. A separate time-only probe passed for a future alarm and an overdue reminder with the screen off and location monitoring stopped. Version 0.3.0 installed and launched on the USB-connected Samsung SM-S948B. The product owner reported that all physical-device acceptance tests passed. Individual timings were not recorded.

## Map place search

Run the Google Play emulator suite with `-e liveGeocoder true` to verify live public-place queries and the search-to-save path. The feasibility probe returned coordinates for a Singapore street address, an MRT station, a named airport shop, and Tokyo Station. Results can vary by device and network. Check cancel, no matches, loss of connectivity, and using an existing saved search location in a reminder offline. Search queries go to the device geocoder. See the [Android Geocoder reference](https://developer.android.com/reference/android/location/Geocoder) and [Google service-specific terms](https://cloud.google.com/maps-platform/terms/maps-service-terms).

The Android 17 emulator suite passed 10 tests with live Maps and Geocoder enabled, including manual pin selection and search-to-Room persistence. Four tests were skipped because their separate probes were disabled. JVM tests, lint, and debug APK assembly passed. The product owner reported that the physical-device place search test passed. Offline delivery from a searched place remains unverified.

For camera placement, open the picker for a new location with precise location granted and location services on. Verify it centers on the current position without setting a pin. Repeat with a saved location, and with location permission denied, to check the existing target and default map behavior respectively.

The product owner confirmed automatic centering on the physical device. After this change, JVM tests, lint, and the debug build passed. The manual-pin and search-to-save tests passed individually. A combined emulator run encountered a touch injection error in the search test.
