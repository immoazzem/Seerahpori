# Catalog-wide format and delivery introduction: partial verification

On the isolated QA branch `qa/book-shelf-format-guide`, the native Home → Books shelf reads the publisher's general format and delivery introduction from the same public HTML response as its listings. It is separate from each title's edition badges, the owned library and the purchase flow. No new network request is needed for the introduction.

**Source:** An anonymous GET of [the official books shelf](https://www.seerahpori.com/books) returned HTTP 200 with no-store on 31 December 2026 at 16:29:26 Asia/Dhaka. The visible paragraph immediately under the bookstore heading distinguished e-book access after purchase from printed-book delivery and optional payment on receipt. All 40 listed cards were marked e-book. No specific print edition, stock, price, order or delivery was confirmed.

**Tested:** [`b86baf4040ed5c54bc994d629a869baa545163e3`](https://github.com/immoazzem/Seerahpori/commit/b86baf4040ed5c54bc994d629a869baa545163e3), tree `11c46cb29a9faa26bf036e42a00348acac5aae80`, production subtree `app/src/main` `27203b12f0b4f28392efbecad750cfaad5ec38d6`. [Single standard public CI job](https://github.com/immoazzem/Seerahpori/actions/runs/52948659670/job/163932519923) **failed at runtime; not rerun**. The baseline native Home → Books control confirmed zero guide paragraphs where one was expected. On the new tree:

- All three targeted parser tests passed, including withdrawal, hidden and ambiguous guides, and keeping edition metadata separate.
- The API 35 Robolectric guest journey reached the native shelf, showed a non-clickable intro and the digital-only card, filtered the shelf, opened the title without that intro, and returned via system Back to the filtered shelf with the intro still present.
- After the Refresh tap, the combined condition (exactly two shelf reads, matching title present, intro gone) did not pass in 18 seconds. Its separate operands were not logged. No conclusion about the cause, publisher or post-refresh UI. Later assertions and the final return to Home were not reached.
- Updated-tree target results: 3 of 4 passed, 1 failed. Local JavaScript player/lesson regressions 27 of 27; the CI JavaScript step did not execute. No Actions artifacts. No live app-network run, emulator, S24, checkout, account operation or signed playback/upgrade test. The v0.4 playback implementation was not changed.

**Next:** In a separate bounded diagnostic, observe the Refresh tap, load-start/read count, and each resulting UI condition independently; distinguish a data-loading failure from a UI observation failure before changing product behavior. LIB-04 stays Partial and LIB-08 Planned; no task is promoted. Nothing merged or released.
