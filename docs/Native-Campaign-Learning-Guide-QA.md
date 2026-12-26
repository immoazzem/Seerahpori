# Guest campaign learning guide

**Entry:** All courses → Quran learning bundle → View campaign terms → Course guide and FAQs. This is native Android UI, not a browser or the ordinary course page.

The [public campaign](https://www.seerahpori.com/lp/quran-shikhi) has a distinct course introduction, six named feature cards, five learning outcomes, one visible instructor card, six audience rows and eleven independently expandable FAQ controls. In a live public browser two answers could remain open; closing one did not close the other.

The reader uses the names, headings, direct rows and summary/answer pair within that exact canonical campaign. It reads plain text, preserves the publisher's Bengali copy and never interprets markup as a destination. It skips malformed, hidden or ambiguous fields. The optional instructor “more” panel, its assets, checkout, coupon, and account information are not read by the guide. Publisher statements in the reading pane are not an entitlement or a transaction.

Opening the guide, refreshing or recreating the screen reads the anonymous campaign again. During refresh the previous response and expanded answers are discarded. The pane has no outbound navigation callback. System Back and the on-screen Back return to the originating campaign, separately from curriculum and books.

## Regression

- On the baseline, an ordinary Kotlin production parse retained no learning guide despite eleven publicly advertised FAQ controls. The [test-only commit](https://github.com/immoazzem/Seerahpori/commit/3f9fa5e6c367a3b21fec7b255877e83089b99ee1) reached the exact guest campaign on [API 35, run 51968828067, reader 160678774673](https://github.com/immoazzem/Seerahpori/actions/runs/51968828067/job/160678774673) and failed to find the native guide entry. The inherited host job passed.
- A parser test exposed decorative SVG descendants causing otherwise visible learning points to disappear. A separate review fixture reproduced a focusable button-role answer being mistaken for static text. The corrections skip complete decorative subtrees and reject interactive field attributes, without treating complex widgets as plain copy.
- The device tests independently read the public source and operate from the real guest entry, then check multiple open questions, accessible expand/collapse, and both forms of Back. A separate instrumentation test substitutes only the anonymous responses to change an already-open answer and then withdraw the guide on Refresh.

PUB-08 remains **Partial**. The 83-row register is unchanged: 20 Native, 36 Partial, 16 Planned, 10 Trial, 1 Web. This does not cover purchase, coupon redemption, account-specific content, hidden biography, a physical S24, signing or release.

## Verified cumulative gate

Branch `qa/native-campaign-learning-guide`, [tested source `ec24ba74e6c4a7966a9dd2eef3a360c4182b7ec8`](https://github.com/immoazzem/Seerahpori/commit/ec24ba74e6c4a7966a9dd2eef3a360c4182b7ec8), [run 51970078053](https://github.com/immoazzem/Seerahpori/actions/runs/51970078053), both jobs green on the first attempt.

- A separate JVM comparison matched all **30** current published fields in order (4 overview fields, 6 feature labels and 6 descriptions, 5 outcomes, 3 visible instructor fields and 6 audience entries), plus **11/11** exact question/answer pairs and their initial disclosure states. All **9** focused unit tests passed; the role-button reproducer no longer returned a static answer.
- [Reader 160682728738](https://github.com/immoazzem/Seerahpori/actions/runs/51970078053/job/160682728738): **46/46** individual invocations on an Android API 35 x86_64 emulator, including the two new guide checks and all 44 inherited ones. From the actual guest search and bundle, the guide matched every tested public field, expanded all 11 FAQ answers individually, kept the first expanded while toggling others, exercised semantic Expand and Collapse actions, and restored the campaign, bundle and original search using both return controls. A separate real Android refresh test used five controlled anonymous responses: a revised answer started closed, the old answer and outcome disappeared, then the entire withdrawn guide and entry disappeared. No outbound action was taken.
- [Host 160682728468](https://github.com/immoazzem/Seerahpori/actions/runs/51970078053/job/160682728468): **318/318** host tests, zero failures, errors or skips; release lint passed; **27/27** JavaScript tests passed.
- Only QA code and documentation were published on the isolated branch. No merge, signing, release or production deployment.
