# Shared Today / Cozyla — Codex handover

Branch: feature/cozyla-shared-today. Never publish to approved channel or modify main without explicit approval. Branch originated at a0ce8e67e20f7b2cf172a4291d4696572a27ef4a; reconcile newer main fixes (especially full verse text) without reverting them.

## Firebase provisioning (user action)
Create a Firebase project, register Android application com.today.reminders, enable Email/Password Authentication, create Firestore in production mode (Australian region if available and appropriate), deploy firebase/firestore.rules before any real data is uploaded. Obtain project ID, Firebase app ID and API key from project settings. Do not commit credentials or service account keys. Client configuration is not an authorization secret; rules are mandatory. Use separate owner and viewer accounts. In Shared Today settings register/sign in owner, consent and create board; register/sign in viewer, copy its UID to owner, approve viewer, enter household ID on viewer and connect. Test using dummy reminders first.

## Codex work
1. Inspect actual branch and latest main; resolve integration safely on feature branch. Compile debug and candidate release, run existing tests and add targeted tests. Inspect workflow/channel controls before triggering anything. No approved release.
2. Audit SharedSetup asynchronous completion: returned Task must reflect activation failures; avoid throwing inside success listeners. Handle partial setup, sign-in changes, invalid IDs, retry/reconnect and disconnect races. Verify cache/worker method signatures and Compose compatibility.
3. Serialize owner publishing across periodic/immediate workers; avoid unbounded queued work and stale payload overwrites. Ensure disconnect/revoke cannot repopulate cache from in-flight work. Handle unchanged snapshots, missing board, permission denied, offline and invalid payload distinctly. Disable Firestore persistent disk cache or explicitly clear it appropriately; exclude sharing preferences and auth state from Android backup/restore without breaking existing local backup behavior. Verify payload limit alignment and rules with emulator tests.
4. Dashboard mode must be genuinely read-only in app as well as widget; suppress quick add/edit paths and local notifications there. Provide clear connection state and manual refresh. Preserve normal phone UI and existing reminders. Keep manual authenticated pairing for first candidate; no insecure QR or shared password shortcuts.
5. Remove notification fallback toggle (already removed), disable previously enabled fallback and cancel only its notification/alarm behavior; preserve widget refresh and update notifications. Audit Board.kt and diagnostics.
6. Verify widget typography, overflow, resize, empty day full verse (merge main fix), stale state and midnight rollover. Do not assume Cozyla launcher supports third-party widgets or sideloading; hardware verification remains manual.
7. Report exact commits, commands, test results, failures, remaining risks and candidate APK location. Do not claim hardware or Firebase production validation without evidence.

## Acceptance tests
- Local-only installation starts and edits reminders without Firebase config or uploads.
- Owner consent required; unauthorized accounts cannot read/write/list household data; approved viewer can read but cannot write; revoke blocks future reads.
- Owner add/edit/delete/calendar/restore publishes latest snapshot; overlapping work cannot regress board; same revision refreshes freshness; invalid snapshots rejected.
- Dashboard renders cached reminders offline with stale indicator; successful reconnect clears stale indicator; authoritative permission denial clears cached reminders without local fallback.
- Disconnect prevents future sync and in-flight cache resurrection; re-pair works; backup does not leak shared state.
- Dashboard cannot edit shared board; local phone reminder and scripture behavior unchanged.
- Notification fallback removed and old enabled state migrated safely.
- Candidate APK only, no approved-channel update, no production release.

## Known limitations
No compilation or emulator/device tests performed in ChatGPT. Firebase project not provisioned. Exact Cozyla model/launcher/Android capabilities unverified. Background WorkManager interval is best effort, not a live guarantee. Manual pairing is intentionally provisional. Current branch is prototype code and should not receive real family data until rules and lifecycle tests pass.
