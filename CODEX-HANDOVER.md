# Today v0.5 — build handover
Preserve the silent, personal, today-only noticeboard. No completion tracking, audible alerts or sharing. Keep the custom arc carry-over icon and tranquil sage palette.

## Build first
Use JDK 17, Android SDK platform 35 and a Gradle version compatible with the Android Gradle plugin declared in build.gradle.kts. Generate a Gradle wrapper if absent. Run `./gradlew :app:assembleDebug :app:lintDebug` and fix compilation errors before changing scope. Pure Kotlin engine checks: `kotlinc app/src/main/java/com/today/reminders/{Schedule,Parser}.kt tests/EngineTest.kt -include-runtime -d /tmp/today-tests.jar && java -jar /tmp/today-tests.jar`.

## Device acceptance (Samsung S24+)
Enable notifications, detailed lock screen content and optionally exact alarm permission. Verify empty board, one reminder, long list, silent updates, reboot, midnight, daylight saving, time zone change, battery saver, notification dismissal and permission denial. Test whether Samsung collapses the board; do not claim guaranteed visibility. Keep notification implementation as baseline. Verify dark theme and large font, gesture navigation and Android 15 edge-to-edge insets. Verify backup restore rejects invalid data without loss. Check voice availability and ambiguous parser confirmation. Verify recurring carry-over and occurrence edits.

## Outstanding
Import verified NSW Eastern Division student attendance term dates from official NSW Education sources, with explicit year coverage and manual corrections; never silently treat unknown years as holidays. Preserve custom calendars. Separate NIV and ESV verse collections and do not distribute copyrighted text without permission. Improve visual layout, archive/delete and undo controls, and test persistence. Android compilation has not been performed in this environment.

## v0.6 update (supersedes outstanding list above)
38 pure Kotlin checks pass; include SchoolDates.kt in the compiler command. NSW Eastern student dates 2026–27 are bundled on fresh setup, with selected weekday public holidays excluded and a warning for uncovered years. Existing calendars are preserved. Verify all local school exclusions. Backup now validates before committing in one preferences transaction; test disk failure and concurrent access on Android. NIV/ESV collections are separate, user-supplied text only; no licensed text bundled. Archive and delete/undo controls added; verify UI on small screens. Remaining: Android build/lint, device acceptance, full visual polish, parser ambiguity and multiple weekday support, carry-over undo, live foreground date refresh, alternative lock screen presentation if needed. Do not describe these as already tested. Prefer a single build/fix/test cycle before adding scope.
