# Native scholarship estimates (SVC-02)

**What a guest can do:** Home → Scholarships → Give → **Estimate a scholarship**. Choose a published count, enter a custom number of learners, or enter a budget in taka. The native screen shows the cost per learner, number of whole shares, estimated total and unused budget. Android Back and the visible Back button return to Give. The Receive tab cannot start a sponsor estimate.

**What it does not do:** no name, phone number, receipt, payment, account operation, application, eligibility decision or reservation. The app does not transmit a budget or count. An estimate is not a confirmed amount. The existing separate link to the official listing remains available.

## Publisher comparison, 26 December 2026

The [public Give list](https://www.seerahpori.com/scholarship) advertised two course-specific options. Each first-party page defaulted to ten learners and offered 5, 10, 20 and a custom count. The interactive website showed:

| Public course calculator | Per learner | Default total | Example budget | Covered | Estimated total | Unused |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| [Seerah Shikkha](https://www.seerahpori.com/scholarship/give/course/seerah-shikkha) | ৳375 | ৳3,750 | ৳800 | 2 | ৳750 | ৳50 |
| [Quran Shikhi](https://www.seerahpori.com/scholarship/give/course/quran-shikhi) | ৳435 | ৳4,350 | ৳920 | 2 | ৳870 | ৳50 |

On both public calculators, custom count 500 was accepted; 501 yielded no valid shares. Budget mode behaved differently: it capped coverage at 500, leaving the excess unused, rather than rejecting the budget. On the first course, a ৳374 budget gave zero coverage and total; a custom count of three displayed ৳1,125. No payment or identity input was used. Separate anonymous first-party HTML reads confirmed both initial summaries, units and selected controls.

## Implementation boundaries

- An action must come from the selected Give card's single first-party course-sponsorship link and per-person price. Receive cards, ambiguous/foreign targets, query-bearing routes, duplicates and unsupported layouts do not become donation actions.
- On opening or refreshing an estimate, the app re-reads the public Give list and verifies that URL, title and per-learner price still identify the same offer. The detail page must independently match the title, unit rate, supported modes, count choices, selected count and initial total. A replaced or withdrawn offer cannot leave its prior results usable. The parser does not read identity inputs, payment form actions, or hidden checkout identifiers.
- Calculations use whole taka, reduce only to complete shares, reject invalid count/values and use checked integer arithmetic. The website’s observed 500-learner behavior is implemented locally, not requested from a pricing API. A future change to the website’s calculation rules that leaves its initial summary unchanged requires a new comparison. No silently inferred final charge.

## Test-first evidence

On test-only [`4e9e9b5c`](https://github.com/immoazzem/Seerahpori/commit/4e9e9b5ca5b9c9ca2795cbdd4d8065a65246ce3c), the [API 35 job](https://github.com/immoazzem/Seerahpori/actions/runs/51942027015/job/160594494690) reached the first real Give card and failed because it had no estimate action. The [host job](https://github.com/immoazzem/Seerahpori/actions/runs/51942027015/job/160594494941) failed only the new lost-offer-identity assertion (274 tests). The same failure reproduced locally (one of six Kotlin/JUnit tests).

The source-level gate subsequently passed **11/11** Kotlin/JUnit tests. Both real anonymous pages also passed the production Kotlin parser via a separate curl-backed local read. The direct local JVM HTTP client timed out; the live Android journey below is the evidence for the app's own transport.

[Candidate `95313b432dbdb20dc1405194493dae8c0c81f43f`](https://github.com/immoazzem/Seerahpori/commit/95313b432dbdb20dc1405194493dae8c0c81f43f), [standard public run 51942680109, attempt 1](https://github.com/immoazzem/Seerahpori/actions/runs/51942680109):
- The first [API 35 job](https://github.com/immoazzem/Seerahpori/actions/runs/51942680109/job/160596579052) passed the new native scholarship journey against both real public courses, including Back to Give and the distinct Receive tab. The two debug upgrade invocations, catalog summaries, both outline journeys, volume and PiP also passed. The following inherited fullscreen Back check failed before the rest of the cumulative suite could be exercised.
- The paused public video stayed at **464,000 ms**. Immediately before the global Back key the test logged **focus package `android`, classroom focused=false**; it was still landscape afterward. The [last green catalog run](https://github.com/immoazzem/Seerahpori/actions/runs/51937992159/job/160581881614) logged the app's package and **focused=true** at the same point. The failed trace establishes the wrong input owner at dispatch, not the identity of that Android window or a playback defect.
- [Host 160596579438](https://github.com/immoazzem/Seerahpori/actions/runs/51942680109/job/160596579438) passed all 281 Android/JVM tests, release lint, and 27 JavaScript tests (zero skips).

## Cumulative qualification

[`20319f158ba6be962243da0f86fc626d3983a084`](https://github.com/immoazzem/Seerahpori/commit/20319f158ba6be962243da0f86fc626d3983a084) changes only the inherited fullscreen **test**, not application code. It keeps the same 7-second readiness budget, same single Back key and 12-second result assertion. Only for this Back dispatch, both the resumed classroom's window focus and Android's active accessibility window must report the app as owner continuously for at least 450 ms; the test checks both again immediately before sending the key. The pre-existing helper still acknowledges only the identified Android fullscreen tutorial, not unrelated dialogs. There is no resend of a missed key, forced orientation, or direct invocation of the app's Back handler for this fullscreen check.

[Complete public run 51943804635](https://github.com/immoazzem/Seerahpori/actions/runs/51943804635):
- **[API 35 x86_64 reader 160600130863](https://github.com/immoazzem/Seerahpori/actions/runs/51943804635/job/160600130863): 40/40 instrumentation invocations passed, first attempt.** Guest Home → Scholarships → Give opened each actual course. Default ten, preset five, Bengali custom count three, non-multiple and below-minimum budgets, a budget above 500 shares on the first course, Return to Give and Receive without a sponsor control all passed. At ৳375, three learners cost ৳1,125; at ৳435, three cost ৳1,305. The two budget examples in the table exactly matched Android. These were real application screens with Compose test interactions and anonymous Android HTTP reads, not a simulated calculator or a physical handset.
- This run reproduced the condition the old test missed: before readiness, Android held focus and the classroom did not. This time the single fullscreen Back was dispatched only after the actual classroom owned input for **490 ms**; the original return-to-inline, orientation, same-decoder and playback assertions passed. The two upgrade invocations used disposable debug builds. The inherited catalog and public preview checks also stayed green; the two outline journeys preserved both on-disk markers and recent state.
- **[Host 160600130597](https://github.com/immoazzem/Seerahpori/actions/runs/51943804635/job/160600130597): 281/281 Android/JVM tests** (zero failures, errors or skips), **release lint passed** and **27/27 JavaScript tests** (zero skipped). This includes source withdrawal/price and identity mismatch, invalid numeric input, the two different 500-person rules, removal of a stale estimate after refresh and rejection of another course’s response.

**Register:** SVC-02 moves from Planned to Partial. **83 total: 20 Native, 35 Partial, 17 Planned, 10 Trial, 1 Web**. Actual sponsorship, final charged amounts, receipts, learner access, signed upgrade and physical S24 behavior remain unverified. The separate 240p playback discrepancy is unchanged. There was no merge, release, deployment, paid runner or spend.
