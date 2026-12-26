# Guest campaign instructor disclosure

**Entry:** All courses → Quran learning bundle → View campaign terms → Course guide and FAQs → instructor → **আরও পড়ুন**. It expands inline rather than navigating to a different person or website. **কম দেখুন** collapses it. The biography is the publisher's text, not a claim independently verified by this app.

## Publication contract

A public Chromium check of the [official campaign](https://www.seerahpori.com/lp/quran-shikhi) operated the control twice in each direction. In the named instructor card its ordinary button changed from `aria-expanded=false` to `true`, and the single same-card target lost its `hidden` attribute. Three paragraphs became readable (350, 229 and 220 characters, separated by blank lines). Closing restored exactly the original rendered section. No course or account action was taken.

The initial guide retains only the published name, role and visible excerpt as an identity. It does not store the hidden biography or a cross-request DOM ID. A native tap fetches the same anonymous canonical page afresh and resolves the current matching control for that identity. A changed visible identity, missing/ambiguous ID, malformed teaser, competing control, changed label, extra action, or unrelated hidden element is not an alternate source. No scripts, assets, external links or form actions are used to supply the profile. Paragraphs are discarded on collapse, guide refresh and exit. A failed network read can be retried; withdrawal removes the obsolete control.

Read more and Show less expose Android accessibility Expand and Collapse. The inline text is inserted above the same button, retaining paragraph order and independently expanded FAQ state. System Back and the on-screen Back remain guide→campaign; bundle and catalog search remain in their existing history.

## Regression

- The [test-only commit](https://github.com/immoazzem/Seerahpori/commit/d370bdc41969ebb53c6eb2797f0bb079a35943e8) reproduced the missing native control in [API 35 run 51976354934, reader 160702496477](https://github.com/immoazzem/Seerahpori/actions/runs/51976354934/job/160702496477). The name and excerpt were present before the control lookup failed. The inherited host gate passed.
- The parser fixtures separate a valid explicit public control from a hidden lookalike, a control that targets another card, an ambiguous ID, an invalid visible excerpt and a stale identity. The review fixture reproduced a malformed intervening excerpt being skipped but its panel remaining accessible; the fix requires the exact last retained ordinary excerpt.
- The live device journey starts at guest search and compares all paragraphs to the public control's own target. A second device test controls only the anonymous source, changes text between display and tap, finishes an obsolete read after refresh, and withdraws a control before a new tap.

The [first implementation gate](https://github.com/immoazzem/Seerahpori/actions/runs/51977632059/job/160706539226) reached the second guide visit after comparing all three paragraphs, confirming accessible expansion/collapse, retaining the open FAQ and returning by system Back. During the later return, the test's nested Espresso idle/Compose-semantic poll overlapped a layout pass (`performMeasureAndLayout called during measure layout`); a suppressed exception reported concurrent observer access. The new tests now observe the same exact semantics on the Android UI thread without nesting another idle wait. No production behavior or existing acceptance check was removed. That attempt's host gate was 326/326, release lint and 27/27 JS.

PUB-08 remains **Partial**. The 83-row register is unchanged: **20 Native, 36 Partial, 16 Planned, 10 Trial, 1 Web**. Only this observed campaign layout is supported here. This change does not verify other campaigns, paid/account-only content, physical S24 behavior, signing or a release.
