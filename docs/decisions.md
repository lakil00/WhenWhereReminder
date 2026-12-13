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

## Use a visible foreground location service for active monitoring

The owner selected a persistent monitoring notification and accepted battery use associated with location checks during eligible windows. The service becomes the primary source of location evidence. The app keeps user consent, monitoring state, and its Stop monitoring action visible. Location remains local and fixes remain transient. This supersedes continuous reliance on geofence callbacks for arrival detection. The inexact window alarm and deferred repair decisions still apply to scheduling and recovery.

The geofencing baseline posted after about 4 minutes 28 seconds in one screen-off emulator run. Reboot restored schedules, but the baseline did not post with the default GPS injection when fused fixes were unavailable. A test location provider allowed it to post after reboot. These observations support testing a visible monitoring option and do not establish guaranteed delivery or timing.

## Use Google Maps for map-based place selection

The v0.2.0 location editor offers a map picker alongside device location and manual entry. Tapping the map places a pin and draws the saved radius. Confirmation returns coordinates to the existing editor; the app saves the user's label, coordinates, and radius to Room.

Google Maps Compose integrates the map picker directly into the Compose app. Maps SDK for Android requires a billing-enabled project and a restricted Android API key. Keep Places, Geocoding, and Street View outside the initial scope. The SDK collects request metadata and can collect map interactions. Key restrictions should bind the application ID and signing certificate. The owner approved Google Maps. Gradle reads `MAPS_API_KEY` from the ignored `secrets.properties` file and passes it to the Android manifest. The APK contains the client key, so keep its restriction to Maps SDK for Android and the authorized package and signing certificates. Map browsing requires internet access and does not request device location permissions.

MapLibre Compose offers a provider-independent renderer. Choose separately licensed hosted tiles or a local map dataset. The public OpenStreetMap raster tiles have attribution, caching, and usage requirements and prohibit offline bulk downloading. An offline dataset increases preparation and update work but can keep map viewing local. Preserve the existing local reminder evaluation and location entry paths with either choice.

## Check security before a local push

Use the tracked `.githooks/pre-push` hook to check the history reachable from the checked-out commit for common credential patterns and sensitive filenames, then run Android Lint against its clean working tree. The hook prints no matching credential values. This is a baseline check. Dependency CVE and APK scans are separate.

Activate it once per clone with `git config --local core.hooksPath .githooks`. Push other branches from their own checkout so lint analyzes the intended source. If a check fails, investigate locally and rerun it before publishing. Local Git hooks only apply to clients that honor hooks and can be bypassed with `--no-verify`.

## Keep due time reminders pending

Time-only and OR reminders use a single local date and time. Their time condition becomes due at that instant and remains due until delivery, completion, or deletion. A disabled reminder can catch up after it is enabled again. Reconciliation on alarm, app resume, reboot, and periodic repair provides delivery opportunities even if the location service is stopped. Scheduling uses inexact alarms and Android controls when background work runs.

Location-only and OR location conditions can match a fresh inside fix as soon as monitoring is active, including the first fix when already inside. AND retains the original inclusive-start, exclusive-end window. Both delivery paths claim the same reminder revision atomically. Room migrates existing records to AND and makes unused time and location fields nullable.

## Search for saved places with Android Geocoder

Use explicit searches through Android Geocoder from the existing map picker. The device's geocoding service receives the query, and availability and result quality can vary. Keep queries and alternatives transient. Selecting a result moves the pin, and saving uses the existing user-specific local location record. The app neither shares saved results across users nor uses saved records to answer later searches. Policy documentation is linked in the testing guide.

For a new blank location draft, request a bounded foreground position fix to set the initial map camera when precise location is already granted. Keep entered coordinates and existing saved targets as the starting view. Camera centering does not select or save a location.
