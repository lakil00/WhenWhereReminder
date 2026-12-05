# Verification

Run `gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` after meaningful changes. With an authorized USB device or running emulator, use `gradlew.bat :app:connectedDebugAndroidTest` for the Room and native notification tests. The notification test grants the app notification permission if needed and removes its synthetic records afterward.

## Rule tests

Cover the four time/location combinations, duplicate prevention, completed and disabled reminders, expired windows, an already-inside device at window start, and modification with delivery state reset. Verify boundary instants, invalid input, stale location evidence, and stale events after mutation.

## Emulator

Use a Google Play system image and inject synthetic coordinates through Extended Controls. Install the APK using Android Studio or ADB. Exercise reminder and saved-location CRUD, relaunch persistence, permission denial and revocation, and notification tap and completion actions. Simulate entry before, during, and after a window and confirm repeated entry yields one alert.

## Physical device

Install the debug APK on a supported Google Play services phone with USB debugging enabled. Grant precise foreground location, background location, and notifications through the app and Android settings. Test real movement across the radius with the screen off and the app backgrounded. Test starting a window while already inside, creating a reminder while inside, process death without force-stop, reboot and unlock, and deleting or editing an armed reminder. Record expected and observed outcomes, Android version, permission state, and approximate delivery delay. Keep personal coordinates out of the repository.

## Android limitations

Force-stop can suppress scheduled work and callbacks until the app is manually reopened. Doze, unavailable fixes, disabled location services, background geofence batching, inexact alarm delivery, and manufacturer battery policies can delay or prevent delivery. A delayed check may fall outside the window. Physical-device acceptance is pending until these scenarios are observed.

## Opt-in live-location check

Unlock the USB-connected phone and turn on location services. Run the commands below to compare two active reminders, one centered on the current fix and one far away. The test uses foreground location, grants the app precise location and notifications if needed, then removes its test reminders and saved locations. Geofence crossing and background delivery are covered by the physical acceptance sequence.

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest
adb -d install -r app/build/outputs/apk/debug/app-debug.apk
adb -d install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -d shell am instrument -w -r -e liveLocation true -e class com.example.whenwherereminder.notification.LiveLocationTest com.example.whenwherereminder.test/androidx.test.runner.AndroidJUnitRunner
```

## Physical-device acceptance sequence

1. Install the debug APK and open the app. Create a saved location with a synthetic latitude and longitude, then create, edit, disable, re-enable, and complete a reminder. Relaunch the app and verify the records. Delete the reminder before deleting its saved location.
2. Grant notification access, precise foreground location, and background location separately in the app. Save a location using a current fix. Create a reminder for that location with the current time inside its window. Check the title, description, and location in the notification. Verify the tap opens the corresponding reminder and repeat with a second reminder to test the completion action.
3. Create a reminder targeting a place you can walk to safely. Enter it before the window and verify silence. Stay inside through the start with the screen off. Record if and when the notification arrives. Exit and re-enter to check duplicate suppression.
4. Repeat with entry during the window and outside the window. For reboot recovery, create a future reminder, reboot and unlock before its start, and enter its radius with the app closed.
5. Revoke background location and notification access in turn and verify the app displays the relevant diagnostics. Restore the permissions after testing.

Geofence registration is limited to the first 100 eligible reminders ordered by window start. Other reminders can still be evaluated by window checks and deferred reconciliation. A window shorter than the system's alarm delay can pass without an evaluation. A reminder may be missed if the process dies after the app claims delivery in SQLite and before Android accepts the notification.


[System Notification] Background shell session 'shell-17' (`adb -d install -r app/build/outputs/apk/debug/app-debug.apk...`) finished with exit status 0. Full output was saved to `C:\Users\lakil\.android\studio\agent\conversations\WhenWhereReminder-e40800321f08610a7faaae96d9e473\f9242d86-e95f-44d0-87e4-a0d4fbda568a\session\agent\shell-logs\shell-17.log`. Call `interact_shell` with `sessionId="shell-17"` and `action="status"` if you need to inspect its final output.