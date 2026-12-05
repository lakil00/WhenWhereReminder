# Development checklist

- [x] Inspect the Android Studio starter and verify the build toolchain.
- [x] Write the MVP requirements, architecture, decisions, and validation plan.
- [x] Verify baseline debug assembly, template unit tests, and Android lint.
- [ ] Add the pure Kotlin rule engine and the ten required unit test scenarios.
- [ ] Add Room persistence, saved locations, and Material 3 reminder management. Verify CRUD and persistence.
- [ ] Wire geofences, window alarms, native notifications, and revision-aware duplicate prevention.
- [ ] Implement progressive permissions, diagnostics, reboot restoration, and deferred reconciliation.
- [ ] Run unit tests, lint, and debug assembly. Install and smoke-test on an available Google Play emulator or phone.
- [ ] Record physical-device acceptance results and remaining limitations. Set the app version to 0.1.0 before milestone delivery.

## Baseline environment

Android SDK platform 37.0, minimum API 24, and target API 37. Gradle Wrapper 9.6.0, Android Gradle Plugin 9.5.3, Kotlin Compose plugin 2.2.10, Compose BOM 2026.02.01, Java bytecode target 11, and Android Studio JDK 25.0.4.1. Git 2.56.1.windows.1 was available. The terminal needed a session-local JAVA_HOME pointing to Android Studio's bundled JDK.

Debug assembly, template JVM tests, and lint succeeded. No emulator or physical device was listed by ADB. Device installation and MVP behavior remain unverified.
