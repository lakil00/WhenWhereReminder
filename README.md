# WhenWhereReminder

Right time. Right place.

A personal Android app for reminders that require both a local date and time window and presence within a target location. Create reminders with a time window, select or save a location, then choose Start monitoring on the list. An ongoing notification shows whether monitoring is waiting or checking location. Use Stop monitoring from the app or the notification. See the testing guide for current verification and Android delivery limits.

Open the project in Android Studio and sync Gradle. Use the IDE's Gradle JDK, or set JAVA_HOME to the installed JDK for the terminal session.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
adb devices -l
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The MVP targets Android devices with Google Play services. See [requirements](docs/requirements.md), [architecture](docs/architecture.md), [roadmap](docs/development-roadmap.md), [testing](docs/testing.md), and [decisions](docs/decisions.md).
