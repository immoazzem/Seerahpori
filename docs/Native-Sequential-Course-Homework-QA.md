# Three ordinary course outlines in one native guest visit

**30 December 2026, Asia/Dhaka.** From Home → All courses, one Android API 35 guest session opened **Seerah → Quran → Ummul** in order. Each Back restored the exact full-title query and the same ordinary course card. The earlier third-selection timeout did **not** recur. This is a successful sequence, not a diagnosis or a product fix.

- Branch: `qa/native-group-loader-boundary`. [Previous isolated check at `6f17397782709e11ee441c496f5b67945a78899b`](https://github.com/immoazzem/Seerahpori/commit/6f17397782709e11ee441c496f5b67945a78899b); [tested `0c85d7cd51b20c6af56b8b1d8da87ca30b6761ae`](https://github.com/immoazzem/Seerahpori/commit/0c85d7cd51b20c6af56b8b1d8da87ca30b6761ae).
- [Run 52671829434, job 163004704394](https://github.com/immoazzem/Seerahpori/actions/runs/52671829434/job/163004704394), standard public runner: **415/415 host checks**, zero failures, errors or skips; **27/27 JS**; release lint passed. **3/3 Android invocations**: v0.4.0 debug seed, v0.5.0 debug install-over verification and the uninterrupted three-course journey (128.579 seconds). One run, no retry; zero uploaded artifacts.
- Only the [device test](https://github.com/immoazzem/Seerahpori/blob/0c85d7cd51b20c6af56b8b1d8da87ca30b6761ae/app/src/androidTest/java/dev/mh/seerahpori/UmmulCatalogRouteDeviceTest.kt) and its branch-limited workflow changed. All **85** files under `app/src/main` have the same tree, `3c9d02b1dfcda660222f21933857f5d84d268be0`, as [product `bb421b6e6b30f2222776e2d5c88a6c6828458be7`](https://github.com/immoazzem/Seerahpori/commit/bb421b6e6b30f2222776e2d5c88a6c6828458be7). Local JavaScript checks were also 27/27. Kotlin, lint and Android results are from the hosted job.

## What a guest could see

| Ordinary course | Modules | Visible class rows checked | Public homework labels | Filter | Tap to observed ready state |
| --- | ---: | ---: | ---: | --- | ---: |
| [Seerah Shikkha](https://www.seerahpori.com/courses/seerah-shikkha) | 9 | 62/62 | 58 | All 58 marked rows retained with original numbers/titles; four unmarked rows excluded | 3,535 ms |
| [Quran Shikhi](https://www.seerahpori.com/courses/quran-shikhi) | 16 | 55/55 | 0 | No filter on this public outline | 1,932 ms |
| [Ummul Muminin](https://www.seerahpori.com/courses/ummul-muminin-11) | 13 | 26/26 | 0 | No filter on this public outline | 1,083 ms |

The 143 ordinary rows were individually scrolled into view and matched by number and title. The 58 positive badges were non-clickable labels. The 58 filtered Seerah rows are a second presentation of some of the 143, not 58 additional classes. For each excluded row, the check searched the whole filtered list with its module expanded rather than mistaking an offscreen lazy-list row for a missing row. A missing public badge means **not marked on the public outline**; it says nothing about assignments available to an enrolled learner.

Independent anonymous no-redirect checks of the [catalog](https://www.seerahpori.com/courses) and the three course pages returned HTML 200/no-store at 09:29:37, 09:29:39, 09:29:51 and 09:30:00 respectively. Their canonical URLs, H1s and row-local markup agreed with the table. The emulator made its own fresh public reads at 09:43:23–09:43:25; the ordinary course card, canonical H1, independent markup and production parser agreed for each target.

## How selection and Back were checked

1. One actual MainActivity opened the catalog once. Each transition cleared the old query and typed the exact published Bengali title. Before the one tap, the field value, the one-result count (including bundle candidates), the displayed heading, a displayed URL-derived card tag and exactly one enabled, displayed **View details** action all agreed.
2. Each selection remained in the same MainActivity, showed loading and reached a native detail whose heading matched that course’s canonical H1, with no observed error, sign-in, withdrawal or external UI. The keyboard was visible immediately before the Quran and Ummul taps, not the Seerah tap. The timings are sampled instrumentation observations, not network latency measurements: in one Seerah poll the successive checks reported both loading and ready during the transition.
3. Back from the Seerah mixed module, and from the first module on the other two courses, restored the previous catalog and full query. The check re-read the field and verified the same URL-derived card before typing the next title. **One catalog visit, three details taps, three verified Back returns**; no re-launch or retry in between.

The [original failing three-course run](Native-Public-Homework-Outline-QA.md) used a generic action and did not record target identity or terminal native state. [The isolated Ummul result](Native-Group-Loader-Ummul-Route-QA.md) had already succeeded. Neither those runs nor this new successful sequence determine why the old 45-second wait expired. No authenticated learner, homework submission, enrollment, checkout, paid class, playback test, physical S24, owner-signed update, merge or release was part of this check. **83 tasks unchanged: 20 Native, 36 Partial, 16 Planned, 10 Trial, 1 Web.**

**Next distinct guest feature:** the [Quran bundle](https://www.seerahpori.com/bundles/quran-shikhi-bundle) publishes a separate *হিসাবটা দেখুন* comparison. At 09:34 Dhaka, the anonymous page distinguished buying the items separately (৳৪,৫০০) from the bundle (৳৫০০) and stated the saving (৳৪,০০০, ৮৯%). The native price card already shows offer figures; its parser does not read that separate labeled comparison. A read-only comparison scoped to that exact publisher panel, with changed/missing-row controls, would add a distinct PUB-07 feature without entering checkout.
