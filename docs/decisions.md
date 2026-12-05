# Technical decisions

## Preserve the starter toolchain

Keep the existing package, application ID, and Gradle configuration while establishing a baseline. Use the Android Studio JDK for terminal builds where Java is absent from PATH. Add dependencies incrementally and verify compatibility with the existing Android Gradle Plugin and Kotlin setup.

## Evaluate in local civil time

Use a single date with an inclusive start and exclusive end. Reject overnight ranges and already expired windows. Resolve scheduling using the current device timezone and reconcile after clock or timezone changes. Use the earlier offset for an ambiguous boundary and clamp a nonexistent boundary to the first valid instant. Reject windows whose resolved boundaries collapse.

## Prefer inexact alarms for the initial implementation

Schedule a window-start check with AlarmManager and use geofence callbacks for arrivals. Start without exact-alarm access and evaluate using the actual event processing time. Revisit optional exact scheduling if physical-device testing shows a material gap. WorkManager is used for deferred repair.

## Require current location evidence

Use recent geofence evidence or a bounded current-location request. An early geofence entry alone cannot prove the phone is still inside at the window start. An unavailable fix leaves the reminder pending for another eligible event.

## Snapshot saved location values

An existing reminder retains its location name, coordinates, and radius when a saved location is edited. Selecting the location again updates the reminder snapshot. SQLite restricts deletion while any reminder references the location. Editing a reminder increments its revision and resets notification eligibility. Toggling enablement preserves prior delivery for that reminder.

## Claim delivery before posting

Claim a reminder revision in Room before posting. Use a stable Android notification tag and release the claim on a reported delivery failure. Prefer suppressing duplicate alerts if the process dies after the claim and before Android accepts the notification. The completion action includes the revision and cannot complete a later edit.
