# Architecture

Compose screens observe ViewModel state backed by Room and Flow. A repository owns reminder mutations and saved-location reference checks. The rule engine receives a time, reminder snapshot, and location evidence through Kotlin types and is testable on the JVM.

Use Google Play services geofencing for entry events. Consume a recent entry fix in memory when available, or make a bounded fused location request. A failed active-window fix can schedule one deferred retry for that event. Route geofence, alarm, and system broadcast events through a shared evaluator. Use WorkManager for durable event handling and a 30-minute deferrable repair pass. The alarm wakes evaluation for the next upcoming start. Register up to 100 eligible geofences in start order and update registrations when execution state changes. Reconcile registrations on launch, reboot, and relevant permission or clock changes.

Treat each edited reminder revision as a distinct delivery attempt. Validate the current revision and all eligibility conditions before claiming delivery in Room. Use a stable notification identity for retries. Re-check current state before delivering delayed work and cancel outstanding work on deletion, completion, or disablement. Room and NotificationManager cannot share a transaction. A process death between claim and posting can suppress an alert for that revision. A reported permission failure releases the claim.

Persist reminder state and location targets. Keep evaluation fixes transient. Disable Android backup for reminder data to preserve the local-only requirement.


[System Notification] Background shell session 'shell-9' (`$env:JAVA_HOME = 'C:/Program Files/Android/Android Studio/jbr'...`) finished with exit status 1. Full output was saved to `C:\Users\lakil\.android\studio\agent\conversations\WhenWhereReminder-e40800321f08610a7faaae96d9e473\f9242d86-e95f-44d0-87e4-a0d4fbda568a\session\agent\shell-logs\shell-9.log`. Call `interact_shell` with `sessionId="shell-9"` and `action="status"` if you need to inspect its final output.