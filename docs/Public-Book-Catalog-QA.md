# Public bookstore native discovery QA

24 December 2026 · development branch based on 08843c36d337c3d9cee6c91dd85924ad4f4733c8

## Contract observed

Anonymous HTTPS requests to the official website returned 200 HTML at the exact URLs:
- https://www.seerahpori.com/books — 39 public book cards, 39 distinct detail URLs; each exposed a format and price. The count is live, not a fixed catalog size.
- https://www.seerahpori.com/books/qurais — paid e-book, public metadata, separate author/publisher, 12 published contents headings and price panel.
- https://www.seerahpori.com/books/nobojatoker-1000-nam — free e-book, public metadata, separate author/publisher, four published contents headings and price panel.

The public catalog uses `main article.book-card`, `a.book-card__link`, the observed title/author/formats/current and original price/discount classes. Detail uses the observed `.book-layout`, `.book-top__grid`, `.book-byline__name`, `.book-meta li`, sibling `.book-layout__side .book-price-card` and published `.book-toc__name` headings. No real book text, prices, title inventory, images or authentication credentials are bundled in the repository.

## Design and safeguards

The Book catalog action from Home and the owned-library header opens a native Compose catalog with title/author/format search and public detail screens, even when signed out or the private shelf cannot load. Back returns to the prior app screen. Current website prices are displayed verbatim, not recomputed. The official page action only opens the canonical product detail URL after a user tap; the app never invokes checkout, claims, downloads, grants access, or infers ownership. Existing authenticated book data loader, PDF reader, login and player code are unchanged.

Public fetch uses a new Jsoup request with no Android CookieManager, no redirect and bounded response, first-party HTTPS catalog or narrowly validated detail paths only. Unexpected page shape fails closed rather than pretending there are no books.

## Verification to date

- Pure Kotlin compiler 2.0.21, declared Jsoup 1.24.1 and JUnit 4.13.2: first synthetic parser suite passed 6/6. The exact compiled parser then read 39/39 live public catalog cards from fresh anonymous curl HTML. Direct JVM networking hit UnresolvedAddressException in the cloud environment; Android transport is not verified.
- The live HTML check exposed an initial bug not modeled by the first fixture: the price card sits beside, not inside, the top section. The regression fixture now models the sibling price panel and the selector is corrected. The corrected exact source at c4e9d372ca6ea1f45db148af6b9b1297902c5ad8 was independently re-fetched and verified against all three Git blob hashes. Kotlin 2.0.21 / Jsoup 1.24.1 / JUnit 4.13.2 compiled and passed all 6 revised tests. Fresh anonymous public HTML fetched by curl was parsed by the compiled exact production source: 39/39 catalog entries exposed price and format; the paid detail had one price panel and 12 contents headings, and the free detail had one price panel and four contents headings. This verifies the corrected host parser, not Android networking or Compose.
- Synthetic Compose test added for search, opening native detail, explicit official page link and back preserving search. Not compiled or run on this branch.
- Existing Android SDK/Gradle build, live guest/signed-in navigation, real device, and same-signer upgrade checks remain open. No paid CI, no purchase or claim, no signed APK, no release.

## Next

Run `./gradlew :app:testDebugUnitTest :app:lintRelease`, then network-free synthetic Android UI checks and public catalog in an emulator. Compare owned vs not owned with an authorized account without mutating it. Restore stable update path before distributing a new APK. LIB-04/LIB-05 are Partial, not completed; book claims, orders, pricing and entitlement reconciliation remain separate tasks.
