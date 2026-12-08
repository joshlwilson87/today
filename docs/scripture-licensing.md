# Scripture translation licensing

Today is intended as a free non-commercial family reminder app. The bundled WEB library remains the offline fallback.

## Proposed NIV and ESV libraries

Request written permission for a fixed collection of approximately 90 short passages per translation, bundled in a signed Android APK and displayed one passage per calendar day, including Android home/lock-screen widgets and a family dashboard. No AI processing, advertising, paid access, audio, or modification of the licensed text is intended. Include required notices and reference/translation labels. Confirm permission for public GitHub release distribution and source repository storage separately.

- ESV: https://www.crossway.org/permissions/ ; https://www.esv.org/api/
- NIV: https://www.biblica.com/permissions/ ; https://www.biblica.com/permission-request-form/

General quotation limits include proportional text restrictions; do not assume that a 90-passage library automatically qualifies.

## API alternative

ESV API permits eligible non-commercial mobile apps subject to its terms, including cache and distribution limits. API.Bible offers eligible non-commercial NIV licensing; confirm translation-specific caching and offline display conditions. API.Bible requires cache refresh at least every 30 days.
https://care.api.bible/article/401-caching-content

Do not commit API credentials or embed shared secrets in a public APK. Do not fetch or bundle protected text before confirming applicable permissions. Keep WEB and existing user-supplied custom libraries working independently. If an API route is chosen, use explicit expiry, attribution, and offline WEB fallback; no expired licensed cache display.
