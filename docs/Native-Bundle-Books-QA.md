# Included books: bundle → bookstore (QA branch)

From **Home → All courses**, a guest can search/select the Quran bundle and tap **View book details**. The app opens the native book details, not the browser. Both the public bundle and the current official public book catalog have to list the exact first-party book URL before the app fetches that offer. Catalog membership is not ownership. The normal bookstore, related titles, explicit official page actions and separate campaign path remain intact.

**Back** returns to the same list position in the selected bundle; a second Back restores the course search/category. If the site removes a book from the catalog, the app does not fetch its details. It offers Back or a clearly labelled manual handoff to the original official listing, and never opens that handoff automatically. Unrecognized, transactional or non-book URLs do not become native book targets.

Anonymous checks on 25 December 2026 found 14 unique included book pages on the published Quran bundle: all 14 matched the separate 40-title public catalog. Two sampled entries returned public book-detail layouts. The app has no hard-coded count or title list. The new live API 35 check compares the current list with independently read source links, intersects with the current catalog, and verifies one current book's detail/title. A separate deterministic host/device journey tests the shell, search, included-book navigation, Back and safe fallback with invented metadata.

QA only. No account, reader text, enrollment, purchase, claim, checkout, signing, main change or release. PUB-03/LIB-05 remain Partial. The full register is unchanged: **83 = 20 Native / 34 Partial / 18 Planned / 10 Trial / 1 Web**.

## Verification, 25 December 2026

- [Tested application source 0307ebab](https://github.com/immoazzem/Seerahpori/commit/0307ebabce3312873ba10980c103d45ec53c724e); [host and emulator run 51733226587](https://github.com/immoazzem/Seerahpori/actions/runs/51733226587), both successful.
- [Host job 159926848012](https://github.com/immoazzem/Seerahpori/actions/runs/51733226587/job/159926848012): Android host unit/Compose suite, release lint, and 27/27 JavaScript regressions passed.
- [API 35 job 159926848762](https://github.com/immoazzem/Seerahpori/actions/runs/51733226587/job/159926848762): 23 successful instrumentation invocations including the new bundle journey, anonymous live bundle/catalog/offer comparison, debug upgrade from 0.4.0 preserving data, classroom/reader and public playback. The deterministic journey also exercises Android system Back, retention of bundle position and search, a deliberately unlisted book with no detail request or auto-handoff, a later re-listing on Refresh, and the unchanged explicit handoff for an included course.
- On the [pre-fix emulator run](https://github.com/immoazzem/Seerahpori/actions/runs/51732560404/job/159924735992), the same user journey failed waiting for the native book title: the old action sent the learner outside the app. Earlier host compilation also caught an unrelated callback-binding regression introduced while adding the test seams; the final source preserves the existing learning-guide callback, and its unmodified test passes.

These results belong to a QA branch and a standard x86-64 Android emulator. They are not a physical S24 Ultra test or an owner-signed release. The next distinct public navigation gap is a course's *related bundle* link; its existing deliberate official-page handoff has not been changed here.
