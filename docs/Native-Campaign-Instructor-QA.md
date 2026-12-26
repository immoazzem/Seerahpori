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

## Verified cumulative gate

- [Tested source `437bc6c4727d7503f2265a9faa388bcd21a5088d`](https://github.com/immoazzem/Seerahpori/commit/437bc6c4727d7503f2265a9faa388bcd21a5088d) on `qa/native-campaign-instructor-disclosure`; [run 51978755035](https://github.com/immoazzem/Seerahpori/actions/runs/51978755035) completed successfully. The production source is unchanged from the first implementation gate; only the new tests' frame observation and diagnostics changed.
- [Android reader 160710108818](https://github.com/immoazzem/Seerahpori/actions/runs/51978755035/job/160710108818): **48/48** invocations on API 35 x86_64. Compared by class and method against the preceding green guide run: all **46** inherited invocations remain in order, plus the two instructor journeys. The guest path verified all three actual paragraphs (350/229/220 characters), both controls, accessibility expansion and collapse, an independently open FAQ, returning by system and visible Back, and preserved bundle search.
- The controlled Android journey recorded **3 guide loads and 3 explicit detail reads**. No profile was read during guide load. A tap used revised text, closing discarded it, a delayed result completing after a refresh never returned to the screen, and another control withdrawn between guide load and tap was refused while the public excerpt remained.
- [Host 160710108562](https://github.com/immoazzem/Seerahpori/actions/runs/51978755035/job/160710108562): **326/326** host tests, zero failures/errors/skips, release lint passed and **27/27** JavaScript tests passed. Separately, a focused JVM run passed all **17** guide/instructor parser tests, and independent public-document comparison plus a fresh production detail read matched the same three paragraphs.
- No merge, release, signing, deployment or physical-device validation. This is not full site parity.
