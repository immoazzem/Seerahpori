# Enrolled quiz overview (25 December 2026)

**QA branch only. The installed v0.4.0 remains the known playback baseline.** This is an improvement to the existing QUI-03 native screen, not a new quiz engine or a full-parity release.

## What a learner can see

Signed-in Home → **Quizzes** now shows the provider’s page summary, the selected course’s progress text and four labelled statistics, and the next quiz’s section and title. The page copies displayed labels and values: it does not calculate a grade, turn a dash into zero or predict which lesson comes next. The next card is informational. The existing listed-lesson and leaderboard controls remain separate and require a deliberate tap. Reading the overview does not open either destination.

## What is checked

The source pattern came from a consented, read-only look at the enrolled dashboard. Only the page structure, static labels and first-party route shapes were used. A separate boolean-only live check confirmed the dashboard header and course sections, the four labelled statistic pairs in order, the next lesson’s presence in its own course list, and that the offered controls were visible. No values or identifiers were retained in that check. Tests use invented counts, names, course slugs and UUIDs; no user HTML, account identifiers, cookies, questions or paid lesson material are included.

- The app requests only the fixed first-party quiz overview for a current ready session with an enrolled course. Before display it matches each group’s ranking slug and exact, query-free lesson routes against the enrollment list.
- A login response, cancelled/stale session, missing next lesson, unknown completed/no-enrollment layout, inconsistent groups or unrecognised actions cannot produce a definitive "no quizzes", a made-up result or a lesson link.
- Summary, search and next-card data are held only in the current screen. Switching accounts removes the old overview. There is no offline private quiz catalog.

## Verification

- Baseline `36afd0f0f7bad9c9c3dbb7326e0891bf3a8cd84c`: four synthetic cases failed (unknown empty layout, row from another course, changed action URL, unknown result row). On the corrected parser, eight synthetic metadata, enrollment and session tests pass.
- The same native Home → Quizzes → change account journey exercises the parser and rendering with a synthetic transport. It asserts the exact summary and progress, next metadata, one read per valid enrollment fetch and no automatic lesson/ranking launch.
- The 27 existing JavaScript media and lesson-tool tests also pass locally.
- [Implementation commit `4694f75fd9f7542336f668622c62eb53e247e553`](https://github.com/immoazzem/Seerahpori/commit/4694f75fd9f7542336f668622c62eb53e247e553); [public standard Actions run 51671260330](https://github.com/immoazzem/Seerahpori/actions/runs/51671260330), both jobs **passed** on that source.
- [API 35 emulator](https://github.com/immoazzem/Seerahpori/actions/runs/51671260330/job/159723929647): 14 passing instrumentation invocations, including the new native quiz journey, separate v0.4 seed/install-over/data-preservation checks, prior scholarship/books/guest checks, PDF reader, and public preview playback.
- [Host suite and release lint](https://github.com/immoazzem/Seerahpori/actions/runs/51671260330/job/159727092680): `:app:testDebugUnitTest`, `:app:lintRelease` and the 27 JavaScript regressions passed. The first host job was stopped by HTTP 429 fetching a Robolectric dependency; the rerun passed without changing the commit.

Live-device limits: the signed-in provider page was inspected in the browser, not on a handset by this candidate. The real enrolled app-to-site round trip, signed update and physical S24 Ultra are unverified. No live quiz, grade, submission, purchase or account change was performed. Result-only and different provider layouts still need separate read-only verification. Fully interactive course grading is a different task (QUI-04/05).

The 83-task register is unchanged: **20 Native, 32 Partial, 20 Planned, 10 Trial, 1 Web**.
