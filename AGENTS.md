# WhenWhereReminder

- Communicate with the product owner in Korean. Write code, comments, documentation, and commit messages in English.
- Keep the app local-first. Never commit credentials, signing material, local SDK settings, generated outputs, or personal coordinates.
- Preserve the application ID unless the product owner approves a change.
- For Android development tasks, load and apply relevant official Android Studio skills before implementation or verification. Select skills based on the task.
- Keep the rule engine independent of Android APIs. Add regression coverage for changes to reminder eligibility or delivery state.
- Update the checklist in docs/development-roadmap.md and record significant decisions in docs/decisions.md.
- Run unit tests, Android lint, and the debug build at milestone boundaries. Report device validation separately with observed results.
- Use local feature branches. Obtain explicit approval before publishing or pushing. Activate the tracked pre-push hook with `git config --local core.hooksPath .githooks` in each clone. Resolve credential findings and lint errors before pushing.

## Autonomous execution

- If work stalls or attempts keep repeating without new evidence, stop the repetition immediately. Recheck the reasoning and assumptions, review the evidence, and use targeted web research when useful before choosing a different next step.

- Proceed with routine coding, workspace edits, Gradle builds and dependency resolution, tests, emulator ADB and APK deployment, and local Git operations within the authorized project scope.
- Prefer workspace-write sandboxing. Allow network access for development dependencies when the active policy permits it. Use configured approvals for operations outside that scope.
- Use the Android emulator before physical-device acceptance. Keep physical walking tests for the product owner after emulator verification.
- Obtain explicit approval for destructive filesystem operations, disk or system configuration changes, access to unrelated personal files, and external publication. Never enable unrestricted filesystem access without explicit approval.
- Keep completion and approval notifications free of source code, credentials, paths, task details, and personal information.
