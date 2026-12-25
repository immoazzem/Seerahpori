# Related books in the native catalog (LIB-05)

Guests can use Home → Books, filter the catalog, open a book and follow a title from the provider's “more books” shelf without opening a browser. Back returns to the previous detail at the position where they left it. Another Back restores the filtered catalog. The existing explicit official-site handoff remains separate.

Only the visible, labelled product recommendation shelf is accepted. Cards retain the provider's title, author, current price, separate previous price and discount if present, in the published order. Self-links and duplicate, external, query-bearing, account, checkout or reader destinations are ignored. A related title no longer in the currently loaded public catalog is shown as unavailable; it is never fetched. Account-library offers do not gain public catalog navigation or imply ownership. No credentials, real course/book text, customer records, checkout, claims or private reader media are bundled or submitted.

## Evidence

- Against the previous parser, a synthetic, visibly advertised related card failed to produce a shelf; the other 10 existing bookstore tests passed. After the fix, all 14 focused JVM checks passed, including that regression, hidden/ambiguous/out-of-scope markup, route rejection, deduplication and independent current/struck price handling. The earlier 27 JavaScript player and lesson checks passed unchanged.
- A local read-only parser check against an anonymous public detail page on 25 December found eight published targets; their order, titles, current prices and previous prices agreed with independently scoped source markup. The application has no hard-coded title, price or shelf size.
- The shared native guest navigation check uses invented data, not an account or a real book: Home → Books → subtitle search → first detail → offered second native detail → Back to the original related-card position → Back to preserved search. It also covers a visible non-catalog title that cannot be opened and verifies no external handoff fires. The separate guest HTTPS device check compares currently advertised paid/free books' shelves with the source and resolves a current related public destination.

## Boundaries

This slice stays within existing **Partial** LIB-04/05 rows. The full register remains 83 tasks (20 Native, 34 Partial, 18 Planned, 10 Trial, 1 Web). Hosted debug tests are not an S24 Ultra signed installation, and not verification of purchase, claim, reader entitlement, delivery, private account or server changes. A useful next public-only check is the format-specific savings and access/delivery information the provider prints beside each offer; do not infer a universal price, guarantee, or entitlement.

## Hosted proof, 25 December 2026

App source [ae3712b66e3fbc8077a849304d211d55b7af59c9](https://github.com/immoazzem/Seerahpori/commit/ae3712b66e3fbc8077a849304d211d55b7af59c9) already passed [20 API 35 instrumented checks](https://github.com/immoazzem/Seerahpori/actions/runs/51717852027/job/159877107701). Two host attempts on that head stopped before tests when Maven Central returned HTTP 429 for Robolectric's 159 MB native host runtime. No test was removed or made optional.

[Final tested head b002b5394ca067564d16512c33d41a0f4701e074](https://github.com/immoazzem/Seerahpori/commit/b002b5394ca067564d16512c33d41a0f4701e074), branch `qa/native-related-books`: [run 51719563920](https://github.com/immoazzem/Seerahpori/actions/runs/51719563920) passed both jobs. This second commit only fixes host dependency retrieval: the same exact JAR/POM published by Maven Central are checked against pinned SHA-256 values, with Google's documented Maven Central mirror as another source. The temporary, exact-coordinate test repository is not used in the app build. Offline Gradle verification of the single downloaded coordinate passed.
- [Host + release lint + JS (159882690564)](https://github.com/immoazzem/Seerahpori/actions/runs/51719563920/job/159882690564): `:app:testDebugUnitTest` and `:app:lintRelease` passed; JS 27/27.
- [API 35 emulator (159882690346)](https://github.com/immoazzem/Seerahpori/actions/runs/51719563920/job/159882690346): 20 successful instrumented invocations, including the new guest related-detail/Back journey, separate live guest public catalog/related metadata, existing debug install-over/data preservation, classroom, reader and public preview playback.
