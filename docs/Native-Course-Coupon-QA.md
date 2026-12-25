# Public courses: coupon entry notice

The [Ummul Muminin course](https://www.seerahpori.com/courses/ummul-muminin-11) has a small “কুপন কোড আছে?” control in its own public price card. It is a place to enter a code, not a published code or a discount for every learner. The enrollment link and the bundle/campaign pages are separate destinations.

In the Android course catalog, the native price card shows the provider's price, previous price and stated saving unchanged. If the current course page exposes the verified, visible button, the card explains where to enter a code. Only a deliberate tap opens that **same canonical course page**, not checkout. A refreshed page that no longer has the button loses the notice. An ambiguous, disabled, hidden, misplaced or changed control fails closed. Cards outside the two verified public route types are not taken as evidence of an offer.

## Verification on 25 December 2026

- [Red host](https://github.com/immoazzem/Seerahpori/actions/runs/51770927977/job/160047850716): of 243 tests, the new ordinary-course parser case and the shared native guest journey failed before the implementation. [Red emulator](https://github.com/immoazzem/Seerahpori/actions/runs/51770927977/job/160047850320): the guest journey could not find the ordinary-course notice.
- [Tested implementation](https://github.com/immoazzem/Seerahpori/commit/17e3f68c510a394e6524dd65b394177b0e2dd1b3) · [full CI](https://github.com/immoazzem/Seerahpori/actions/runs/51771401677).
- [Android host](https://github.com/immoazzem/Seerahpori/actions/runs/51771401677/job/160049376757): unit and Compose journey suite and release lint passed; all 27 JavaScript checks passed.
- [API 35 Android emulator](https://github.com/immoazzem/Seerahpori/actions/runs/51771401677/job/160049376520): 26 instrumentation invocations passed. The anonymous live comparison covered all three currently listed ordinary courses, comparing each course's own price card and requiring the visible prompt on the named sample. The synthetic guest journey used the real native UI and parser, checked that viewing made no external request through its handoff callback, checked the target of the explicit tap, refreshed after withdrawal, and carried on to the separate bundle. Existing upgrade/data retention, PDF and public playback checks also passed.

No coupon code was entered, an input value read, a form opened in the test, or eligibility, checkout or a purchase tested. The UI test captured the destination instead of interacting with a real provider form. No signed release or physical-device acceptance. PUB-04 and PUB-06 remain Partial; BUY-04 (apply a coupon) remains Planned. The 83-row register remains 20 Native, 34 Partial, 18 Planned, 10 Trial and 1 Web.

**Follow-up:** the [native primary free-class shortcut](Native-Course-Primary-Preview-QA.md) now opens the same course’s explicitly advertised, already-supported public lesson. The independent coupon notice, price and enrollment handoff are unchanged.
