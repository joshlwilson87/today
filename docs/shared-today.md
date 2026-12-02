# Shared Today / Cozyla
Status: design contract; not enabled in production.

## Initial release
Optional phone-authoritative sharing to a read-only dashboard. Two-way editing and per-reminder privacy follow only after conflict handling and explicit privacy controls are tested. No automatic upload on upgrade. Existing local reminders remain authoritative until sharing is explicitly enabled.

## Transport
Firebase Authentication and Firestore, with owner UID and explicit viewer membership. Never grant access by knowing a household ID alone. Initial pairing can use separately authenticated accounts and owner approval; QR invitations require a trusted redemption mechanism, expiry and single-use semantics. No service account credentials in APK or repository.

## Data
Versioned snapshot containing reminders and school calendars only, using existing Store serialization. Exclude previous backups, device preferences and scripture text. Preserve stable reminder IDs, recurrence, skips, extras and school calendar IDs. Validate incoming payload and reject unknown versions, duplicate IDs and invalid calendar references before applying. Keep received snapshots separate from local reminders. Use monotonically increasing server revisions, reject stale updates and retain last valid snapshot offline. Enforce a conservative payload limit below Firestore document limits.

## Dashboard
Explicit dashboard mode reads cached shared snapshot, never overwrites local board. Show last successful sync and stale/offline state. Use existing TodayWidget rendering and recurrence evaluation. Schedule background refresh with WorkManager; do not assume a widget process or Firestore listener remains alive. Measure actual latency on Cozyla; real-time delivery may require FCM and compatible Play services.

## Security and setup
Deny all Firestore access by default. Owner writes only; approved viewers read only; viewers cannot grant membership. Test rules in emulator including cross-household access, revocation and unauthorized writes. Configure Firebase separately from production release. No private reminders uploaded unless owner explicitly selects sharing scope; initial setup previews entire shared board and asks for confirmation.

## Acceptance
Local-only upgrade preserves reminders. Pairing, offline restart, deletion propagation, calendar recurrence, invalid payload rejection, revocation, midnight refresh, widget resizing and phone regression tested. No stable release until hardware validation.
