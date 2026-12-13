# Development checklist

- [x] Inspect the Android Studio starter and verify the build toolchain.
- [x] Write the MVP requirements, architecture, decisions, and validation plan.
- [x] Verify baseline debug assembly, template unit tests, and Android lint.
- [x] Implement the pure Kotlin rule engine and its 16 JVM tests.
- [x] Implement Room persistence, saved locations, and Material 3 reminder management.
- [x] Implement geofences, window alarms, native notifications, and revision-aware duplicate prevention.
- [x] Implement progressive permissions, diagnostics, reboot restoration, and deferred reconciliation.
- [x] Set app version 0.1.0. Build the debug APK, run lint and JVM tests, and run connected tests on a physical phone.
- [x] Select a visible location foreground service as the next monitoring design.
- [x] Implement user-controlled monitoring, an ongoing service notification, and a stop action.
- [x] Limit location updates to eligible windows and integrate fresh fixes with the existing rule engine.
- [x] Verify screen-off radius entry, an already-inside window start, and the notification stop action on the emulator with synthetic location input.
- [x] Verify the monitoring resume prompt after reboot on the emulator.
- [x] Verify precise-location and notification permission revocation, and non-force-stop process death on the emulator.
- [x] Verify real entry and delivery during an active window on a physical phone after emulator acceptance.

## Toolchain

Android SDK platform 37.0, minimum API 24, and target API 37. Gradle Wrapper 9.6.0, Android Gradle Plugin 9.5.3, Kotlin Compose plugin 2.2.10, Compose BOM 2026.02.01, Java bytecode target 11, and Android Studio JDK 25.0.4.1. The terminal used a session-local JAVA_HOME pointing to Android Studio's bundled JDK.

## v0.1.0 baseline verification

The debug APK assembled and Android lint succeeded with warnings. All 16 rule engine tests and the starter JVM test passed.

On a USB-connected Samsung SM-S948B running Android 17 (API 37), five standard instrumented tests passed. They covered the app package, Compose reminder creation/edit/deletion, Room database reopening, concurrent notification claims and stale actions, and native notification payload and completion. The separate opt-in live-location check passed on the same phone with the app in the foreground. A reminder centered on the current fix generated a native notification while an active distant reminder did not. See [testing.md](testing.md) for physical movement and background coverage.

## v0.2.0 interface and map

- [x] Show all reminders in a single list with a floating add button.
- [x] Update the application and status bar icons, and use a consistent light and dark palette.
- [x] Select Google Maps for the map picker.
- [x] Verify pin placement, radius preview, and saved locations on the Android 17 emulator. Version 0.2.0 debug assembly, JVM tests, and lint passed. Emulator instrumentation passed six tests, including the live map picker, and skipped three opt-in tests.
- [x] Install and launch version 0.2.0 on the physical phone. The product owner confirmed the map picker worked.

## Local security checks

- [x] Add a pre-push hook for credential patterns in Git history and Android Lint.
- [ ] Add dependency vulnerability and APK scanning before distributing APKs publicly.

## v0.3.0 reminder conditions

- [x] Implement time-only, location-only, AND, and OR reminders.
- [x] Preserve existing reminders through the Room migration.
- [x] Verify all four modes, overdue delivery, migration, and OR duplicate prevention on the Android 17 emulator.
- [x] Verify the new reminder modes on a physical device. The product owner reported all acceptance tests passed on the installed v0.3.0 build.

## Place search

- [x] Check address, transit station, and business branch queries with Android Geocoder on the emulator.
- [x] Add place-name and address search, result selection, and pin preview to the map picker.
- [x] Verify place search on a physical device, as reported by the product owner.
- [x] Center new blank map drafts on a recent device fix when precise foreground location is available. The product owner confirmed this on a physical device.
- [ ] Verify offline alert delivery from a searched location on a physical device.
