# WhenWhereReminder

Right time. Right place.

WhenWhereReminder is a local-first Android app that alerts you when you are within a target radius during a reminder's date and time window. Version 0.2.0 adds a Google Maps location picker and refreshes the Material 3 reminder list and app icons.

## Use the app

- Tap **+** to create a reminder. Set the date, time window, and target location.
- Choose a saved location, enter coordinates, use a current fix, or select **Pick on map** to place a pin and preview the radius.
- Tap **Start monitoring** on the reminder list. Grant precise location and notification access when prompted. Use **Stop monitoring** in the app or its ongoing notification.
- Tap a reminder notification to open it, or mark it complete from the notification.

Location availability, battery policies, and Android scheduling can affect delivery. After reboot, follow the resume prompt if monitoring needs to be restarted. Reminder data stays on-device. Google Maps requires internet access to load its map.

## Build and install

Open the project in Android Studio and sync Gradle. Install Android SDK platform 37 and use the IDE's Gradle JDK. The app supports Android API 24 and above and uses Google Play services. Replace `DEVICE_SERIAL` with the serial of your selected emulator or device.

For map support, enable Maps SDK for Android in a billing-enabled Google Cloud project. Restrict your key to Maps SDK for Android and the package `com.example.whenwherereminder` with the signing certificate SHA-1 of your build. Run `.\gradlew.bat :app:signingReport` to find the debug SHA-1. Set `MAPS_API_KEY` in a root-level `secrets.properties` file. The file is Git-ignored, and the Android client key is embedded in the APK. Builds without a key support manual coordinates and current-location entry.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
adb devices -l
adb -s DEVICE_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
```

## Contribute

Activate the local Git hook with `git config --local core.hooksPath .githooks` after cloning. It checks reachable commit history for common credential patterns and runs Android Lint on the clean, checked-out branch before pushing. Keep credentials, personal coordinates, signing files, and generated APKs out of Git.

See [requirements](docs/requirements.md), [architecture](docs/architecture.md), [roadmap](docs/development-roadmap.md), [testing](docs/testing.md), and [decisions](docs/decisions.md).
