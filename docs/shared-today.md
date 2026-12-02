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

## Candidate verification

1. Install the signed feature-branch Actions artifact on a test device. Before pairing, create and edit a dummy reminder and verify that the local noticeboard and Quick Add work.
2. In a separate Firebase test project, register Android package `com.today.reminders`, enable Email/Password Authentication, and create Firestore in production mode. From `firebase/`, run `firebase deploy --project PROJECT_ID --only firestore:rules` before pairing. Use the project ID, Firebase Android app ID and API key in Shared Today settings.
3. Register separate owner and viewer accounts. On the owner device, consent and create a board. Copy the viewer's account ID into the owner's approval field, then enter the owner's household ID on the viewer and connect.
4. With dummy data, verify add/edit/delete/calendar/restore propagation and repeated refresh. Take the dashboard offline, reconnect, revoke it, disconnect and pair again. Verify the dashboard and its widgets never reveal the local board. An already-offline device can display its last authorised cached snapshot until it receives a server denial or is disconnected locally.
5. On the exact Cozyla model, verify sideloading, third-party widget support, sizing and verse display, rollover, and refresh after reboot or sleep. Periodic refresh is best effort. The candidate is distributed only as a GitHub Actions artifact.
