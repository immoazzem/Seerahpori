# Fresh guest Ummul route and the synthetic course-group boundary

**30 December 2026, 07:32–07:42 Asia/Dhaka.** From a fresh guest Home screen, an Android API 35 emulator opened the uniquely identified ordinary Ummul Muminin course. Its native curriculum matched all **26 public class rows across 13 modules**. The publisher marked none of those rows with homework, and the app showed no individual homework labels or homework-only filter. Back returned to the exact search and the same card. This is the first completed Android result for that isolated route, not an explanation of the earlier multi-course timeout.

- Branch: `qa/native-group-loader-boundary`. [Base proof `c9f621efe342f7384c1b27365528bd8870bf1760`](https://github.com/immoazzem/Seerahpori/commit/c9f621efe342f7384c1b27365528bd8870bf1760); [tested `8e014106639fed2ee73b7fd85c25c952c94c0bb7`](https://github.com/immoazzem/Seerahpori/commit/8e014106639fed2ee73b7fd85c25c952c94c0bb7). Two files changed for the test: the account-isolation host fixture and the branch-limited workflow. The [existing Android route test](https://github.com/immoazzem/Seerahpori/blob/8e014106639fed2ee73b7fd85c25c952c94c0bb7/app/src/androidTest/java/dev/mh/seerahpori/UmmulCatalogRouteDeviceTest.kt) was not edited.
- Product is still [`bb421b6e6b30f2222776e2d5c88a6c6828458be7`](https://github.com/immoazzem/Seerahpori/commit/bb421b6e6b30f2222776e2d5c88a6c6828458be7). All **85** files under `app/src/main` retain tree `3c9d02b1dfcda660222f21933857f5d84d268be0`.
- [Public CI run 52655367256, job 162950389139](https://github.com/immoazzem/Seerahpori/actions/runs/52655367256/job/162950389139): **green**. **415/415 host checks**, no errors, failures or skips; release lint passed; **27/27 JavaScript checks**. **3/3 Android instrumentation invocations:** debug v0.4.0 seed, v0.5.0 debug upgrade verification, and the isolated real guest route. Both apps shared the runner’s disposable debug signing key. One run, no retry, no uploaded artifacts or distributed APK.
- The local checkout had JDK 21 but no configured Gradle cache, Android SDK, adb, emulator or KVM. Local JS was 27/27; the Kotlin, lint and UI results above came from the hosted job, not a local or physical device.

## Why the host gate was instrumented

The [preceding run](Native-Ummul-Catalog-Route-QA.md) timed out while passively waiting 15 seconds for synthetic learner A’s group, before the switch to synthetic learner B. The new [test fixture](https://github.com/immoazzem/Seerahpori/blob/8e014106639fed2ee73b7fd85c25c952c94c0bb7/app/src/test/java/dev/mh/seerahpori/AccountIsolationScreenTest.kt) keeps that timeout and the original A→B assertion. It does not scroll to satisfy the passive check. It separately observes the callback entry and exit, the native group header and row in merged and unmerged accessibility semantics, whether the row is displayed, and whether the empty-course marker exists. A post-timeout inspection cannot turn a failed gate green. No URLs or learner data are printed by the diagnostic.

In the original one-course geometry, the callback reached its return edge once at **5 ms**. At **22 ms**, the header and row were present in both trees and the unscrolled row was displayed. At **37 ms**, after switching to the empty learner, the empty-course marker was present; neither header nor row remained, and the loader had still run only once. These are relative times from that fixture’s clock, not latency guarantees.

A separate 12-course control made two visually similar states distinguishable in the same real native list. All observations used a 2,676-pixel-high test list and one synthetic callback:

| Control observation | Callback at return edge | Header / group row in both trees | Group displayed |
|---|---:|---|---|
| Footer reached with callback deliberately held, 150 ms | No | Neither | No |
| After release, footer in view, 272 ms | Yes (160 ms) | Both | Yes |
| Scrolled back to first course, 306 ms | Yes, same call | Neither | No |
| Scrolled to the group again, 364 ms | Yes, same call | Both | Yes |
| Changed to empty learner B, 385 ms | Yes, no second call | Neither; empty-course marker present | No |

A missing matcher alone therefore cannot distinguish an unreturned loader from an already rendered row that is now outside the lazy list’s composed viewport. Both controls passed. **The historical timeout was not reproduced, so its cause is unknown.** We did not change production code, weaken the assertion, or establish that a real account leaked or that every account boundary is safe.

## What the emulator saw

The native anonymous readers resolved one ordinary [Ummul Muminin catalog entry](https://www.seerahpori.com/courses/ummul-muminin-11); the publisher’s canonical URL, full H1, public markup and parser agreed. The launcher’s full-title search showed one result with the expected URL-derived card identity and one visible View details action. On that single tap the screen went from loading to ready in **3,183 ms**. MainActivity remained in front; the native detail heading matched the publisher. Every numbered row and title was scrolled into view and matched, the filter was absent at the outline, and Back restored the exact query and course. An absent public label means **not marked on the public outline**, not that there are no assignments inside the course.

**Still separate:** the earlier [Seerah → Quran → Ummul sequence](Native-Public-Homework-Outline-QA.md) timed out on the third selection. A fresh-Home success does not establish the cause or prove that sequence. If investigating it next, capture the query, unique card identity and native list/detail state at each transition in the sequence; do not repeat this isolated run as a substitute. No authenticated learner, purchase, enrollment, homework submission, media extraction, physical S24, signed installation, merge, release or deployment was part of this check. The parity register remains **83 tasks: 20 Native, 36 Partial, 16 Planned, 10 Trial, 1 Web**.
