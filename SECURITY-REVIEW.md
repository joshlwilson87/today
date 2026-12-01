# Today security review

## Verified experimental build
- Actions run: https://github.com/joshlwilson87/today/actions/runs/46738581842
- Source: 47d730cb0eb07583b490a83133e1a35076263aa4
- Package: com.today.reminders
- Release compilation, unit tests, non-debuggable check, signing and effective permission allowlist passed.
- APK signature schemes v2 and v3 verified.
- Signing certificate SHA-256: 7193fd91eeee9e2282e1121edece1a19574cfa5ace555052725f2b84e0381bd5

## Effective permissions
- POST_NOTIFICATIONS: quiet reminder/update notifications.
- RECEIVE_BOOT_COMPLETED: restore scheduling.
- SCHEDULE_EXACT_ALARM: reminder refresh scheduling.
- INTERNET: update checks and downloads.
- REQUEST_INSTALL_PACKAGES: user-confirmed self-updates.
- com.today.reminders.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION: AndroidX internal receiver protection.

No microphone, contacts, SMS, location or accessibility permission appears in the audited APK. Dictation delegates to the system speech recognition activity; its provider may process speech externally.

## Update safeguards
Fixed GitHub release endpoint, HTTPS and host restrictions, bounded redirects and downloads, limited transient retries, SHA-256 integrity check, package/version/certificate checks, explicit Android installation confirmation.

## Review procedure
Test the exact signed experimental APK with Play Protect enabled. Record device, Android version, warning text, APK SHA-256 and build identifier. Do not bypass a harmful-app warning. If flagged, request Google review at https://support.google.com/googleplay/android-developer/contact/protectappeals with the exact flagged APK and its evidence. Do not disclose private signing keys or passwords.

Suggested appeal: Today is a personal daily reminder and widget application. Its package installation permission supports only user-confirmed updates of the same application from its public GitHub release repository. Updates are checked for package identity, increasing version, matching signing certificate and SHA-256 integrity. Please review the attached APK and advise which behavior triggered the warning.

## Limitations
This is a source and CI evidence review, not an independent malware scan or Google clearance. Dependency inventory is generated but vulnerability assessment is outstanding. The currently published approved-60 APK predates these hardening changes. No appeal has been submitted.
