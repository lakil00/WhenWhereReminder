# MVP v0.1.0 requirements

- Create, view, edit, delete, enable, disable, and complete reminders.
- Store the ID, title, optional description, local date, start and end times, named target with coordinates, radius, enablement, notification state, and completion state.
- Support location selection from saved locations, manual coordinates, and a current device fix. Use a default radius of 250 m. Support saved location creation, editing, and deletion, with protection for locations referenced by active reminders.
- Provide a reminder list, a create/edit screen, and saved location management using Material 3 in light and dark themes. Use English string resources. Display Scheduled, Active, Notified, Completed, Expired, and Disabled.
- Evaluate with fresh fixes from a user-started location foreground service during eligible windows, and reconcile on window start, reminder mutations, and restoration. Show an ongoing monitoring notification while the service runs and expose a Stop monitoring action. Visibly report when monitoring has stopped or requires the user to resume it. Require location and time simultaneously. Cover early entry, creation while inside, repeated transitions, edits, and deletion.
- Show the title, description, and location in a native notification. Open the reminder on tap and provide a completion action.
- Persist reminders, saved locations, and execution state locally. Support screen-off operation and recovery after normal process death where Android permits it. Restore reminder schedules after reboot and surface any required user action to resume location monitoring.
- Explain progressive permission requests and show diagnostics for unavailable background functionality. Keep reminder data on-device and retain no location history.
- Acceptance requires a successful build, passing rule tests, and observed physical-device results for installation, CRUD, persistence, notification eligibility, duplicate prevention, completion, screen-off delivery, and reboot restoration.
