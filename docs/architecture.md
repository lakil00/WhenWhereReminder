# Architecture

## UI and storage

The Material 3 reminder list shows all reminders and uses a floating action button to open the editor. The saved-location editor accepts manual coordinates, a device fix, or a pin from Google Maps Compose. The picker previews the radius and returns a draft to the editor. Saving writes the label, coordinates, and radius to Room. Reminders snapshot the selected location. Editing a saved location leaves existing reminder snapshots intact.

Compose screens observe ViewModel state backed by Room and Flow. A repository owns reminder mutations and saved-location reference checks. The rule engine receives a time, reminder snapshot, and location evidence through Kotlin types and is testable on the JVM.

## Monitoring and delivery

The implementation uses a user-started Android foreground service of type `location` for active monitoring. Start it from a visible app screen after checking precise location, location services, and notification readiness. Post an ongoing service notification with a Stop monitoring action. Keep reminder alerts in a separate channel. Use fused location updates with a requested 15-second interval during eligible windows, and detach updates when no current window needs them. Feed recent fixes and the current time into the existing rule engine.

Persist the user's monitoring intent, reconcile from Room after process recreation, and separate monitoring intent from actual service state. AlarmManager signals scheduled time checks and WorkManager reconciles reminders. The worker delivers due time-only and OR reminders independently of location monitoring. The location service evaluates AND, location-only, and OR reminders from fresh fixes. Both paths use the same Room revision claim. After reboot, reconcile schedules and post a resume prompt when monitoring was requested and eligible reminders remain. Open the app and start monitoring explicitly from that prompt. Android can recreate a sticky service after ordinary process death where permitted. Cancel the previous geofence callback during reconciliation when migrating an installed build.

Treat each edited reminder revision as a distinct delivery attempt. Validate the current revision and all eligibility conditions before claiming delivery in Room. Use a stable notification identity for retries. Re-check current state before delivering delayed work and cancel outstanding work on deletion, completion, or disablement. Room and NotificationManager cannot share a transaction. A process death between claim and posting can suppress an alert for that revision. During normal service shutdown, finish posting or release the claim. Notification cleanup captures candidate tags before reading Room state so that a newly posted alert survives reconciliation. Both notification channels must remain enabled to monitor location.

Persist reminder state and location targets. Keep evaluation fixes transient. Disable Android backup for reminder data to preserve the local-only requirement.

## Maps integration

Gradle reads the optional `MAPS_API_KEY` from Git-ignored `secrets.properties` and injects it into the Android manifest. The map loads over the network and selecting a pin does not request location permission. Current-location entry uses the separate foreground permission flow. Reminder records and evaluation fixes remain in the app's local data flow. An explicit search sends a name or address to Android Geocoder. Results stay transient until the user chooses a pin and saves it through the existing location editor. For a new blank draft, a bounded foreground location request can position the camera when precise access is already granted. Existing targets and entered coordinates take precedence. The app uses no Google Places SDK.
