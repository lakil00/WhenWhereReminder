# Architecture

Compose screens observe ViewModel state backed by Room and Flow. A repository owns reminder mutations and saved-location reference checks. The rule engine receives a time, reminder snapshot, and location evidence through Kotlin types and is testable on the JVM.

Use Google Play services geofencing for entry events and a bounded fused location request for start-of-window or immediate checks. Route geofence, alarm, and system broadcast events through a shared evaluator. Use WorkManager for deferrable registration repair. Reconcile registrations on launch, reboot, and relevant permission or clock changes.

Treat each edited reminder revision as a distinct delivery attempt. Validate the current revision and all eligibility conditions before claiming delivery in Room. Use a stable notification identity for retries. Re-check current state before delivering delayed work and cancel outstanding work on deletion, completion, or disablement. Room and NotificationManager cannot share a transaction, so explicitly design and test recovery across the delivery boundary.

Persist reminder state and location targets. Keep evaluation fixes transient. Disable Android backup for reminder data to preserve the local-only requirement.
