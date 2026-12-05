# Architecture

Compose screens observe ViewModel state backed by Room and Flow. A repository owns reminder mutations and saved-location reference checks. The rule engine receives a time, reminder snapshot, and location evidence through Kotlin types and is testable on the JVM.

The implementation uses a user-started Android foreground service of type `location` for active monitoring. Start it from a visible app screen after checking precise location, location services, and notification readiness. Post an ongoing service notification with a Stop monitoring action. Keep reminder alerts in a separate channel. Use fused location updates with a requested 15-second interval during eligible windows, and detach updates when no current window needs them. Feed recent fixes and the current time into the existing rule engine.

Persist the user's monitoring intent, reconcile from Room after process recreation, and separate monitoring intent from actual service state. AlarmManager can still signal window boundaries and WorkManager can repair schedules. After reboot, reconcile schedules and post a resume prompt when monitoring was requested and eligible reminders remain. Open the app and start monitoring explicitly from that prompt. Android can recreate a sticky service after ordinary process death where permitted. Cancel the previous geofence callback during reconciliation when migrating an installed build.

Treat each edited reminder revision as a distinct delivery attempt. Validate the current revision and all eligibility conditions before claiming delivery in Room. Use a stable notification identity for retries. Re-check current state before delivering delayed work and cancel outstanding work on deletion, completion, or disablement. Room and NotificationManager cannot share a transaction. A process death between claim and posting can suppress an alert for that revision. A reported permission failure releases the claim.

Persist reminder state and location targets. Keep evaluation fixes transient. Disable Android backup for reminder data to preserve the local-only requirement.
