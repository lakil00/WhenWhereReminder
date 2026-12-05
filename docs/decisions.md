# Technical decisions

## Preserve the starter toolchain

Keep the existing package, application ID, and Gradle configuration while establishing a baseline. Use the Android Studio JDK for terminal builds where Java is absent from PATH. Add dependencies incrementally and verify compatibility with the existing Android Gradle Plugin and Kotlin setup.

## Evaluate in local civil time

Use a single date with an inclusive start and exclusive end. Reject overnight ranges and already expired windows. Resolve scheduling using the current device timezone and reconcile after clock or timezone changes. Define and test daylight-saving gaps and overlaps when implementing window conversion.

## Prefer inexact alarms for the initial implementation

Schedule a window-start check with AlarmManager and use geofence callbacks for arrivals. Start without exact-alarm access and evaluate using the actual event processing time. Revisit optional exact scheduling if physical-device testing shows a material gap. WorkManager is used for deferred repair.

## Require current location evidence

Use recent geofence evidence or a bounded current-location request. An early geofence entry alone cannot prove the phone is still inside at the window start. An unavailable fix leaves the reminder pending for another eligible event.
