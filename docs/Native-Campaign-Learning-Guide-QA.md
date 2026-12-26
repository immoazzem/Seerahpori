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
