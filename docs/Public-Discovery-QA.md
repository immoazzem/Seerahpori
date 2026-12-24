# Public workshop, gift and scholarship discovery QA (24 December 2026)

Cumulative source from 402d4c7. Native public Home routes and scholarship Give/Receive tabs
show read-only information. Existing player/login are unchanged. No account state,
application form data, dynamic checkout identifiers, recipient information, enrollment
or payments are requested or submitted. The explicit official page fallback remains
visible even when public HTML cannot be parsed.

## Verification
- First-party anonymous current public HTML:
  /workshops, zero cards and two explicit empty-state notices;
  /gift, three cards (one legitimately omits summary);
  /scholarship, two give cards;
  /scholarship?tab=apply, two receive cards and one selection notice.
- Exact routes only; active scholarship tab must match requested route. An unfamiliar
  populated workshop layout fails closed instead of being called empty. Gift summary
  is optional because one real listing omits it; no checkout URL or hidden input retained.
- Kotlin/JVM isolated parser tests: 4 red on missing implementation; all 4 green on
  implemented parser; all live anonymous HTML routes above passed on final source.
- Production anonymous Jsoup GET and parse passed all four discovery routes using
  the host JVM via its configured HTTPS proxy; direct no-proxy cloud routing was unavailable.
  This does not verify Android network transport.
- Added a Robolectric native scholarship tab/handoff regression. Android hosted
  branch-only host Gradle suite, release lint, JavaScript regression step and API 35
  emulator debug upgrade/classroom/reader/public-preview all passed at exact source
  `9718bd0`, [run 51574322181](https://github.com/immoazzem/Seerahpori/actions/runs/51574322181).
  The emulator test does not exercise live discovery network or signed APK installation.
- Parity register: 83 rows = 21 Native / 10 Trial / 24 Partial / 1 Web / 27 Planned.
  PUB-09, BUY-07, SVC-01 and SVC-03 advance to Partial, not done.
- Actual workshop listings, eligibility, grants, payment, gifts and real account
  operations remain unverified. No production/signed APK; retain 0.4.0.
