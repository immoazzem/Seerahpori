# Public policy and practice preview QA (24 December 2026)

Cumulative isolated QA from fae6e9f. Existing lesson/player/login flows unchanged.
Settings opens native public privacy, terms and refund readers; Home practice opens
native read-only published difficulty/length and account-warning preview. Explicit
official handoff is available even when public parsing fails. The app does not start
quiz attempts, submit refund requests, send account data, or copy hidden form tokens.
Public wording is fetched live, not bundled.

## Evidence
- Production anonymous Jsoup GET and parse also passed the four routes from the host
  JVM using its normal configured HTTPS proxy; a direct no-proxy route was unavailable.
  This is host transport evidence, not Android network coverage.
- Anonymous GET and parser validation against current public HTML, no session cookies:
  /privacy 9 sections / 20 text blocks; /terms 8 / 14; /refund 5 / 8
  (includes contact guidance); /quiz 4 difficulty choices, 3 lengths and account warning.
- Isolated Kotlin/JVM parser tests: 4 checks, initial scaffold 2 expected failures,
  implementation 4 passed. Tests cover order and bullet preservation, exact allowed
  routes, malformed document/quiz rejection, options and warning without hidden values.
- Added two Robolectric Compose checks for native preview, read-only handoff and
  explicit official opening. Full Android host unit tests, release lint, JavaScript player/lesson-tool regressions
  and standard API 35 emulator workflow passed at exact source `402d4c7`, GitHub
  Actions run [51573237902](https://github.com/immoazzem/Seerahpori/actions/runs/51573237902).
  This tests debug install-over and existing classroom, reader and public-preview flows;
  no owner-signed release or Android live policy transport is established.
- Parity register 83 rows: Native 21, Trial 10, Partial 20, Web 1, Planned 31.
  PUB-11, PUB-12 and QUI-01 move to Partial only.
- All authenticated quiz completion/scoring, policy-driven account operations,
  live Android public transport, guest/signed-in/end-to-end checks and matching
  release signing remain outstanding. Keep v0.4 installed.
