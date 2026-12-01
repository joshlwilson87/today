# Today. — One day at a time.
Early Android source scaffold, not a release. Kotlin/JVM scheduling and parser checks passed (12). Android build has not been compiled: this environment lacks Gradle and Android SDK. Use JDK 17, SDK 35 and Gradle 8.9 to build `gradle :app:assembleDebug`.

## Remaining work before installation
- Compile Android source and fix any build issues; add Gradle wrapper and CI.
- Implement school calendar persistence, verified NSW Eastern dates, exclusions and editor. Do not silently remove term restriction on save (current prototype explicitly warns but still allows saving as ordinary reminder).
- Complete manual editor: weekdays, advance, duration, end, pauses, skip, per-occurrence edits, archive, date picker, undo, ordering. Replace placeholder carry icon with custom rainbow arc. Add settings, dark mode, voice entry, backup and Scripture import/translation selection. Current empty state uses temporary KJV excerpt, not final NIV/ESV content.
- Improve parser for absolute dates, ranges, next weekday, multiple weekdays, ambiguity and fortnight anchor. Current parser is deliberately limited; review every field.
- Test notification visibility and truncation on S24+, notification permission callback, exact alarm permission, restart, time changes, force-stop and battery restrictions. Inexact alarm fallback can be delayed. Add app foreground date refresh and display health checks. No audible alerts or vibration. No sharing or completion tracking.
- Prototype widget and wallpaper only if useful; never overwrite user's wallpaper without explicit consent.
- Current storage is SharedPreferences JSON rather than proposed Room; migrate to Room or validate atomic storage and recovery. Add tests for school calendars, DST, overlaps, persistence, parser ambiguity and UI.
- Keep midnight rollover default; configurable future rollover supported by pure engine helper, not yet wired into Android.

## Test pure engine
`kotlinc app/src/main/java/com/today/reminders/{Schedule,Parser}.kt tests/EngineTest.kt -include-runtime -d /tmp/today-tests.jar && java -jar /tmp/today-tests.jar`

## Version 0.2
Expanded parser, manual calendar persistence and editor, full recurrence editor fields, existing reminder editing, custom carry-over Canvas icon. Calendar dates are manual ISO date ranges for now; official NSW dates have not been imported or verified. Editor uses ISO text date fields pending native date picker. Android UI and persistence have not been compiled in this environment. Parser is deterministic and limited to supported patterns; review all fields before saving. Remaining: speech entry, native date picker, pause-until/skip UI, occurrence-only editing, archive, scripture preferences, backup, visual polish and Samsung testing.

## v0.3
Added native date picker for reminder start/end, voice dictation via Android recognizer, Scripture display preferences and user-supplied verse text, JSON backup/restore with confirmation and rollback, and pause/skip/resume UI. Added a copy-occurrence action; this deliberately does not yet suppress the original occurrence, so true occurrence replacement remains pending. No NIV/ESV text bundled; empty days show a reference until text is supplied. Translation setting labels the user-entered collection, not a translation service. Android UI and backup code have not been compiled or device tested. Existing 20 JVM engine checks pass. Official NSW term dates, visual polish, and Samsung lock-screen validation remain pending.

## v0.4 reliability pass
- Individual occurrence edits now suppress the original occurrence only on save; cancellation leaves the original intact. The recurring series is retained. Existing reminder edits preserve list order.
- Skipped carry-over dates no longer bypass skip logic. Five additional pure Kotlin checks pass (25 total).
- Added sunrise launcher and monochrome notification vector resources, silent notification settings, date-change and exact-alarm permission recovery, and fallback for permission races.
- Android compilation and Samsung device verification remain pending. Official school dates and licensed Scripture text are not bundled. Notification visibility and exact midnight delivery remain subject to OS settings. UI styling and advanced calendar management remain incomplete.

## v0.5
Added system dark palette, lock-screen setup and notification/exact-alarm diagnostics, tighter reminder and backup validation, and carry-over override of a skipped date. 30 pure Kotlin checks passed. Android UI remains uncompiled. Official term dates and separate translation collections are outstanding; see CODEX-HANDOVER.md. Backup validation currently uses rollback after temporary preference writes, not a fully atomic transaction.

## v0.6 pre-handover
Added verified NSW Eastern student dates for 2026–2027 (https://education.nsw.gov.au/schooling/calendars/2026 and https://education.nsw.gov.au/schooling/calendars/2027). New installations get default calendar; existing edits retained. Uncovered years trigger a notice, not guessed dates. Separate user-entered NIV/ESV collections, archive and deletion undo, validation-before-write backup, friendlier date heading. 38 pure Kotlin checks passed. Android SDK build, persistence tests and device UI tests outstanding. No licensed Scripture content bundled. See CODEX-HANDOVER.md.

The GitHub Actions beta APK uses debug signing. The runner's debug key is ephemeral, so an APK from a later run may require uninstalling the earlier build before installing the update. In-place updates across builds require a persistent signing key.
