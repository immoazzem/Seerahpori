# Included books: bundle → bookstore (QA branch)

From **Home → All courses**, a guest can search/select the Quran bundle and tap **View book details**. The app opens the native book details, not the browser. Both the public bundle and the current official public book catalog have to list the exact first-party book URL before the app fetches that offer. Catalog membership is not ownership. The normal bookstore, related titles, explicit official page actions and separate campaign path remain intact.

**Back** returns to the same list position in the selected bundle; a second Back restores the course search/category. If the site removes a book from the catalog, the app does not fetch its details. It offers Back or a clearly labelled manual handoff to the original official listing, and never opens that handoff automatically. Unrecognized, transactional or non-book URLs do not become native book targets.

Anonymous checks on 25 December 2026 found 14 unique included book pages on the published Quran bundle: all 14 matched the separate 40-title public catalog. Two sampled entries returned public book-detail layouts. The app has no hard-coded count or title list. The new live API 35 check compares the current list with independently read source links, intersects with the current catalog, and verifies one current book's detail/title. A separate deterministic host/device journey tests the shell, search, included-book navigation, Back and safe fallback with invented metadata.

QA only. No account, reader text, enrollment, purchase, claim, checkout, signing, main change or release. PUB-03/LIB-05 remain Partial. The full register is unchanged: **83 = 20 Native / 34 Partial / 18 Planned / 10 Trial / 1 Web**.
