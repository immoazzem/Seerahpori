# Public practice setup: choose difficulty and length locally

This isolated QA branch extends the existing Home → Practice preview. The anonymous public page presents two exclusive button groups (four difficulties; 10, 20 and 50 questions) with one explicit pressed button in each. The native screen reads these defaults rather than assuming the first choice, supports changing either independently, shows the combined selection and retains the provider’s account warning. Unknown, disabled, submitting or ambiguously selected controls are not offered.

This is a **local preview**, not a quiz attempt. No answers, identifiers, hidden form data or personal details are collected. The only handoff is the existing explicit button to the bare official setup URL; selections are not transferred. No account linkage, start, play, score, submission or grading has been tested. QUI-01 remains Partial and QUI-02 remains Web. The 83-task register is unchanged (20 Native, 34 Partial, 18 Planned, 10 Trial, 1 Web).

Known limitations: real S24 acceptance and a same-signature release are outstanding. Keep the existing signed app installed.

## Verification · 25 December 2026

- [Tested source `5a0f8fd0bbbccc65a5e559465563a6d3d8e9b261`](https://github.com/immoazzem/Seerahpori/commit/5a0f8fd0bbbccc65a5e559465563a6d3d8e9b261); [standard public Android CI 51702670917](https://github.com/immoazzem/Seerahpori/actions/runs/51702670917): both jobs succeeded on this source.
- The isolated host regression was red in three cases before implementation: ambiguous/missing selected state, disabled/submitting buttons, and extra group contents. After the change, 9 focused JVM tests passed, including all 12 valid default-pair permutations. A separate anonymous GET passed through the production Kotlin parser: four difficulties, three lengths, and exactly one published default in each (মিশ্র and ১০ when checked).
- The [host job](https://github.com/immoazzem/Seerahpori/actions/runs/51702670917/job/159827583360) passed the complete Android host/Compose suite and release lint; all 27 JavaScript player/lesson checks passed.
- The [API 35 job](https://github.com/immoazzem/Seerahpori/actions/runs/51702670917/job/159827583048) logged 18 successful instrumentation invocations. The guest metadata check fetched and parsed the actual public setup page. The separate real native Home → Practice UI test used an invented response, changed each radio group, verified the local summary and refreshed defaults, and checked that only the explicit official-page button hands off the bare setup URL. Existing debug install-over, classroom, PDF and public-preview playback checks stayed green.
- These are different proofs: the API 35 live GET was read-only; choice interactions were tested with invented options. Neither a live quiz nor a paid/enrolled lesson was started by this milestone. No signed update or physical-handset test is claimed.
