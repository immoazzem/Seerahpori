# Scholarship requests: verified empty state and read-only Receive preview

The signed-in **Home → Scholarship requests** screen now distinguishes the provider’s explicit “no applications” state from an unknown, changed or populated layout. The empty screen offers **View scholarship options**, which opens the existing native, read-only **Receive** preview; it does not open the public Give tab, an application form or a submission. If the current state is not recognized, the app makes no claim about eligibility or approval. The learner can explicitly open the official request-status landing page instead.

## Account and data boundaries

- Only the exact first-party private request-status route is allowed. No raw private content, identifiers, application records or account-specific data are stored in the native model or test fixtures.
- Both the dedicated empty message and the expected, unambiguous heading, layout and Receive link are required. An added request card, control, ambiguous empty marker or changed destination is treated as unverified, not empty.
- The Receive preview is loaded as public information without the private client. Loads recheck the current account generation; signed-out/checking accounts cannot fetch request status, and switching accounts or signing out does not leave the old empty state on screen.
- A read-only structural observation verified only the empty-state contract. Pending, rejected and awarded applications, and any new application or submission, remain unverified and unimplemented. The signed-in website was not attached to CI. The public fixtures contain only synthetic structures and generic labels.

## Verification

- Red before implementation: the exact private status route and both native reader cases failed. A follow-up false-empty case (hidden template or contradictory header) also failed on the first implementation. All four focused JVM tests passed on the corrected implementation; they include 14 malformed or ambiguous layouts, route variants and stale/sign-in checks.
- A Compose test starts from the authenticated native Home entry, opens status then the anonymous Receive preview, and signs out before navigating back. A second explicitly switches to another account generation and checks the unverified-state handoff. A synthetic API 35 instrumentation test checks that a changed status cannot become a false “no requests” result.
- [Cumulative host + Android API 35 run 51662719114](https://github.com/immoazzem/Seerahpori/actions/runs/51662719114) on [`bd721cc2`](https://github.com/immoazzem/Seerahpori/commit/bd721cc2482d374ceedf929cda9d7d7ca448beb2) passed both jobs. The host ran Android unit/Compose tests and release lint plus 27/27 JavaScript checks. The API 35 log records all 13 instrumentation invocations passing, including v0.4 debug-update data preservation, reader, PDF, classroom, scholarship and public-player checks. No production-signed update, live populated account or Galaxy S24 Ultra run is claimed.

Parity: SVC-06 moves from **Planned** to **Partial**, not Native-complete. Of 83 tasks: 20 Native, 32 Partial, 20 Planned, 10 Trial and 1 Web.
