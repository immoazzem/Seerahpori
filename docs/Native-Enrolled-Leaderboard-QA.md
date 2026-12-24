# Enrolled leaderboard: course, periods and quiz overview

**QA branch only.** Keep the installed v0.4.0. No stable update, release signer or physical handset is verified by this work.

An enrolled learner can reach the native leaderboard from Home or a course’s quiz overview. The page shows the provider’s introduction, course/period description, podium, personal status, full-list heading and rankings, and scoring note. The site marks the selected period; the app no longer guesses that it is the first tab. The unranked learner’s explicit quiz action opens the **native quiz overview**, not an individual lesson or a graded attempt.

## Boundaries checked

- Observed the real enrolled dashboard and used the three visible read-only period links (month, six months, all time). All offered the same course’s controls, selected the requested period and provided an ordinary link back to the quiz overview. A separate structural check on the current page matched the parser’s headings, podium, full list, personal notice, exact link set and lack of submission controls. No real learner names, ranks, account identifiers, page snapshots or course material appear in the test fixtures.
- Read and display require the current ready account and a course in its enrollment list. A previous account’s delayed result, cross-course period set, conflicting selection, unexpected action or unrecognized page can’t supply rows or a false “no rankings”. No private ranking data persists to disk.
- The learner’s **ranked** personal state, no entries, no entitlement, different server markup and additional course-selecting layouts have not been observed end-to-end. Unknown shapes do not become a fabricated leaderboard. No quiz, payment, submission or account change was initiated.

## Evidence

- On baseline `e9e300b3865a60b7dcd139885f4e69ed668a3684`, all four negative regressions failed before implementation: unknown empty page, cross-course period links, ambiguous active period and changed quiz action. The full nine synthetic Kotlin tests passed after the change. The real parser and routes are used; the small local JVM harness does not access an Android account store. All 27 existing JavaScript regressions also passed.
- The native Compose journey starts at **Home → Quizzes → Leaderboard**, switches periods, verifies the selected control and returned data, follows the provider's overview control back to native Quizzes, then checks that sign-out removes the board. It uses fabricated transport responses. Real Android-to-provider authenticated networking and a physical S24 Ultra were not verified.
- Source: [3ba6ac2a6e3cf5e11166c1b6d15818142a20425c](https://github.com/immoazzem/Seerahpori/commit/3ba6ac2a6e3cf5e11166c1b6d15818142a20425c). [GitHub Actions run 51679367049](https://github.com/immoazzem/Seerahpori/actions/runs/51679367049).

- The [API 35 device job](https://github.com/immoazzem/Seerahpori/actions/runs/51679367049/job/159750744873) passed all 15 instrumentation invocations, including the leaderboard journey, two v0.4 debug install-over steps, existing quiz/scholarship/classroom checks, PDF and public playback.
- The [host job](https://github.com/immoazzem/Seerahpori/actions/runs/51679367049/job/159753853300) passed Android unit tests, release lint and 27 JavaScript regressions on the same source. Its first runner hit Maven Central HTTP 429 resolving dependencies; the targeted retry passed without a code change. Both hosted jobs finished green.

This strengthens existing QUI-06. The 83-task register remains **20 Native, 32 Partial, 20 Planned, 10 Trial, 1 Web**.
