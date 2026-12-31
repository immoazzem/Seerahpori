# What a learner pays on a scholarship

Home → Scholarships → Give → Preview shares by learner count. The native preview can now distinguish the ordinary course price, the scholarship cost for one learner, and the learner’s own contribution. The previously verified donor and publisher shares remain separate. Choosing a preset changes its estimated totals, not the one-learner comparison. There is no checkout, account flow, payment, or claim of eligibility.

The public [Seerah Shikkha](https://www.seerahpori.com/scholarship/course/seerah-shikkha) and [Quran Shikhi](https://www.seerahpori.com/scholarship/course/quran-shikhi) pages publish their comparisons under the same heading but use different labels and order. Public page text observed 31 December 2026:

| Per learner | Regular price | Scholarship cost | Donor | Publisher | Learner |
| --- | ---: | ---: | ---: | ---: | ---: |
| Seerah Shikkha | ৳2,500 | ৳870 | ৳375 | ৳495 | ৳0 |
| Quran Shikhi | ৳1,500 | ৳500 | ৳250 | ৳250 | ৳0 |

No figures are hard-coded. A missing learner contribution is **not** zero. Each campaign must publish a unique, visible comparison with all five labels. The donor and publisher amounts must match the already-validated campaign; the sum of the three shares must agree with the stated per-learner cost. Unclear or withdrawn breakdowns are omitted while independently verified presets remain usable. No personal details are needed.

## Isolated verification

Base proof `a6475f6e4fccad5fff962af19bb1ddfd45ffb3b1`; branch `qa/scholarship-cost-breakdown`. Product `d916038a66e7506dbdaa7744d9b62eca7cc99166`, corrected test `320dfcf6ae8b679f71d1cdc65c7363d7d6f18177`, same `app/src/main` tree `91a51a53e7f0e5a7a42247f22d913e104d78dd46`.

[Initial standard public run](https://github.com/immoazzem/Seerahpori/actions/runs/53033834540/job/164216533293): 27/27 JS passed; test compilation stopped at line 22 because a public property exposed the internal synthetic fixture. This same diagnostic was reproduced independently with Kotlin 2.2.21 and the committed test/parser sources. Changing only the fixture property to private compiled; both parser tests passed locally (JUnit 4.13.2, Jsoup 1.24.1, platform seams, no Android UI). The [single corrected run](https://github.com/immoazzem/Seerahpori/actions/runs/53034225016/job/164217807013) follows.

**Corrected outcome: PARTIAL, job red.** 27/27 JS passed. Of four named host checks, three passed (no skips or errors). Both independent parser tests passed, including the missing, conflicting, duplicate and hidden terms and preserved-preset cases. The opt-in live check loaded the guest Give shelf and both actual campaign documents without credentials, compared independent definition-list extraction to the production parser and confirmed all figures above. Run output records both `PUBLIC_BREAKDOWN` witnesses.

The API 35 Robolectric guest test entered from Home, opened Scholarships → Give → the native preview, and verified regular ৳120, scholarship ৳40, and explicitly published learner ৳0 using synthetic metadata. It tapped native Refresh, then timed out after 18 seconds at line 38 waiting for **both** the second read count and a visible preset. The log does not distinguish those conditions. Native withdrawal, post-refresh preset selection, Back and the final zero-launch assertion were **not reached**. Neither a product refresh failure nor a harness-only failure is established. No runtime retry. Zero uploaded artifacts on either run.

**Next:** Independently observe the same Refresh tap, recording the start/return of the second read and querying the rendered semantics without first waiting on its counter. Verify that the breakdown disappears while the preset still works, then Back to Give and Home. No emulator, physical S24 Ultra, signed update, account, application or payment was tested. Do not count this gate as full parity or a release.

## Follow-up: withdrawal qualified on the native host

Branch `qa/scholarship-refresh-observation`, [tested `d59a033126d00330896ed6c669589ed3a3d89e4d`](https://github.com/immoazzem/Seerahpori/commit/d59a033126d00330896ed6c669589ed3a3d89e4d), [one standard public CI run/job](https://github.com/immoazzem/Seerahpori/actions/runs/53048619298/job/164265279490). Production commit `d916038a66e7506dbdaa7744d9b62eca7cc99166`, unchanged `app/src/main` tree `91a51a53e7f0e5a7a42247f22d913e104d78dd46`. Only the host test and branch-scoped workflow differ from the previous proof. Four of four targeted host tests passed (two parser, two fresh API 35 Robolectric guest activities); JavaScript media/lesson controls 27/27. Zero failures, errors, skips or uploaded artifacts. No retry.

- Historical control: native Refresh returned in 4 ms. The counter-first wait expired in 18,005 ms with only the original document start/return and zero preset-tree queries. Without tapping again, a UI-first wait observed the second start/return at 18,021/18,024 ms after the tap, and the correct refreshed tree in 60 ms of polling. This isolates the **host wait's observation order**, not a broken app refresh or a physical-device latency claim.
- Fresh independent guest: Home → Scholarships → Give → preview showed the published per-learner comparison. A single Refresh returned at 2 ms; second document started at 7 ms and returned at 10 ms. At 43 ms after the tap (41 ms polling), title and preset each matched once, and there were no learner-cost lines. With the top summary on screen, all three withdrawn values and the comparison heading were absent, while both published share labels remained.
- On that same fresh activity the five-learner preset produced synthetic donor ৳85 and publisher ৳115 at 60 ms. Back returned to Give, then Home at 133 ms. Both activities finished with exactly two document starts, two returns and zero external launches.
- Controlled synthetic anonymous document withdrawal, not a live publisher change. The previous gate supplies the separate live two-campaign comparison. No emulator, physical S24, account, payment, signed upgrade, full regression, merge or release. No parity task is promoted to complete.
