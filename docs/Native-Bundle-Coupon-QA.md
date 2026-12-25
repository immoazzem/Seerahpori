# Public bundle coupon notice

The official [Quran Shikhi bundle](https://www.seerahpori.com/bundles/quran-shikhi-bundle) shows a Bengali “Have a coupon code?” button in its own price card. The button is not a published coupon or a promise of a discount. The separate campaign has its own terms and handoff.

In the native bundle detail a guest now sees the option next to the publisher's unchanged price. The only button there opens the canonical public **bundle page** on an explicit tap. It does not open the campaign or checkout, discover a code, validate eligibility or apply a coupon. When the provider no longer shows the control, refresh removes the notice and keeps the usual page link. An ambiguous, disabled, hidden or unrelated control does not imply coupon availability. A changed provider layout may make the notice disappear until independently verified again.

## Evidence

- Pre-fix [host](https://github.com/immoazzem/Seerahpori/actions/runs/51763601197/job/160024255110) and [API 35](https://github.com/immoazzem/Seerahpori/actions/runs/51763601197/job/160024255564) both failed the same guest journey: the bundle had a published coupon prompt but no native notice.
- A [first Android live check](https://github.com/immoazzem/Seerahpori/actions/runs/51764199052/job/160026165709) caught an over-strict candidate: the official button also contains a text-free, decorative SVG. Verified the real anonymous markup and added the icon to the fixtures instead of weakening the price-card scope or accepting hidden labels. The first candidate's separate host run stopped in Robolectric's Maven artifact fetcher before UI assertions.
- [Tested source](https://github.com/immoazzem/Seerahpori/commit/c9d84c98cd92d2640eb9991f624728db085dfed1).
- [Standard-runner CI 51765421374](https://github.com/immoazzem/Seerahpori/actions/runs/51765421374) passed on this exact source. [Android host](https://github.com/immoazzem/Seerahpori/actions/runs/51765421374/job/160030095919) ran the guest journey and three dedicated parser tests, release lint and all 27 JavaScript player/lesson-tool checks. Anonymous fixture data covers no automatic navigation, unchanged prices, explicit handoff to the bundle itself (not checkout or the campaign), disappearing control on refresh and Back to the same filtered course.
- [API 35 emulator](https://github.com/immoazzem/Seerahpori/actions/runs/51765421374/job/160030095438) passed all 26 instrumentation invocations, including that native journey, the live anonymous bundle-page comparison (published final/original price and stated saving unchanged, visible coupon-entry control independently observed), separate campaign, 0.4.0 debug upgrade/data retention, PDF and public preview playback. The official target was captured in the deterministic journey, not launched to interact with a real coupon form.

PUB-06/PUB-07 remain **Partial**; BUY-04 (applying a coupon) is still **Planned**. Register unchanged: **83 = 20 Native / 34 Partial / 18 Planned / 10 Trial / 1 Web**. No account activity, checkout, coupon checks, production signing, merge, release, deployment or handset test.

Ordinary-course price cards were verified separately in the [course coupon notice pass](Native-Course-Coupon-QA.md). The bundle may not imply a discount or eligibility on another page.
