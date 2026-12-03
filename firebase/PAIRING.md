# Automatic household discovery — proposed protocol

Existing v1 viewer QR and manual household entry remain supported. No production rules change is required for v1.

For v2 use a cryptographically random 128-bit or larger request ID, not a short guessable code. The signed-in viewer creates a request containing its UID and server creation time. QR contains the request ID and viewer UID, never credentials.

The owner scans, reads the request by exact ID, verifies UID and expiry, and explicitly confirms. In a single atomic batch the owner creates the existing viewer approval and writes the household ID to the request. Rules must verify ownership of that household and the viewer approval using getAfter. The request must be immutable except for this one completion transition. The viewer reads its own completed request and connects using the existing server-verified enableDashboard path. A completed request is not itself an access grant.

Rules requirements:
- No collection listing.
- Creation only by the matching authenticated viewer; server timestamp and strict field allowlist.
- Exact-ID reads by authenticated users for pending requests only; completed request readable only by its viewer (and optionally its approving owner).
- Completion only while pending and within ten minutes, by the owner of the supplied household, with the matching viewer approval in the atomic batch.
- No overwrite, replay or reassignment of completed requests.
- Viewer may delete its own request; expired requests must not be usable.
- Existing board rules remain unchanged; revocation continues to deny board access.

Before deployment, emulator tests must cover unauthorized creation, guessed/list access, expiry, mismatched UID, non-owner completion, missing approval, replay, revocation and successful atomic completion. Keep manual fallback for older clients and undeployed rules.

This is a design proposal, not deployed rules or implemented v2 pairing. Production rules deployment requires explicit coordination. Avoid logging request IDs or QR payloads.
