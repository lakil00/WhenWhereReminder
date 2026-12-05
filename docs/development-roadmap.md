# Development checklist

- [x] Inspect the Android Studio starter and verify the build toolchain.
- [x] Write the MVP requirements, architecture, decisions, and validation plan.
- [x] Verify baseline debug assembly, template unit tests, and Android lint.
- [x] Implement the pure Kotlin rule engine and its 16 JVM tests.
- [x] Implement Room persistence, saved locations, and Material 3 reminder management.
- [x] Implement geofences, window alarms, native notifications, and revision-aware duplicate prevention.
- [x] Implement progressive permissions, diagnostics, reboot restoration, and deferred reconciliation.
- [x] Set app version 0.1.0. Build the debug APK, run lint and JVM tests, and run connected tests on a physical phone.
- [ ] Observe a real geofence crossing, screen-off window-start delivery, and reminder restoration after reboot on a physical phone.

## Toolchain

Android SDK platform 37.0, minimum API 24, and target API 37. Gradle Wrapper 9.6.0, Android Gradle Plugin 9.5.3, Kotlin Compose plugin 2.2.10, Compose BOM 2026.02.01, Java bytecode target 11, and Android Studio JDK 25.0.4.1. The terminal used a session-local JAVA_HOME pointing to Android Studio's bundled JDK.

## Verification

The debug APK assembled and Android lint succeeded with warnings. All 16 rule engine tests and the starter JVM test passed.

On a USB-connected Samsung SM-S948B running Android 17 (API 37), five standard instrumented tests passed. They covered the app package, Compose reminder creation/edit/deletion, Room database reopening, concurrent notification claims and stale actions, and native notification payload and completion. The separate opt-in live-location check passed on the same phone with the app in the foreground. A reminder centered on the current fix generated a native notification while an active distant reminder did not. See [testing.md](testing.md) for physical movement and background coverage.
