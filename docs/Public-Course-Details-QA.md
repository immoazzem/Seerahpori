# Native public course details, bundle and help QA

24 December 2026 · QA-only branch based on 66ba09ae43316379dca4fcee741040f13a93de55

## Observed website contract and scope

Fresh anonymous public GETs (no sign-in or POST) showed the 3 course detail pages use `.course-head__title`, instructor/benefit blocks, `.curriculum__module` with lesson titles and disclosed free-preview links, `.faq__item`, and `.price-card`. The public bundle uses `.bundle-course__link` and `.bundle-book`. Homepage uses `.home-faq__item` and `.contact-cta`.

Implemented from Home → All courses → View details, separate from enrolled study. Native detail shows the live public title, course description, teacher, benefits, published price/offer, stats, expandable public module headings and lesson titles, published FAQs and bundle course/book metadata. Existing app-supported free previews are launched only if advertised by the same course with the public free tag; other lesson titles stay read-only. Native Help and contact from Home shows expandable FAQs and selectable published phone/address, with a user-initiated official-site link only. No sign-in, enrollment, access inference, checkout, claims, forms, payment, contact send or quiz/account mutation. No new media path or authentication code. Provider-specific purchase and eligibility stay on the official page.

Public networking is anonymous and bounded: canonical first-party detail routes only, strict 200 HTML without redirect, fail closed on unexpected markup/canonical mismatch. Included items may open only verified first-party course/book detail URLs on explicit tap. The bundle's observed promotional course URL is not whitelisted; it is displayed as read-only metadata.

## Verification

- Kotlin 2.0.21 / Jsoup 1.24.1 / JUnit 4.13.2: five new synthetic parser tests failed against the deliberately unimplemented interface; after implementation all five and the 12 existing public course/book tests pass (17/17).
- Exact compiled parser on fresh anonymous public HTML: Quran course 16 modules / 55 lesson headings / 10 existing free preview links / 11 FAQs; Mothers of the Believers 13 / 26 / 5 / 7; Seerah course 9 / 62 / 5 / 6. All 3 displayed prices parsed. Bundle 15 included entries and price, homepage 5 FAQ entries plus phone and address. Temporary public HTML removed after the checks. No paid lesson text, account data or question bank stored.
- Synthetic Android Compose UI tests cover course detail, explicit official-page click, preserving search on Back, native help and FAQ. The hosted Android host job passed the entire `:app:testDebugUnitTest :app:lintRelease` command (3m33s) and all 27 JavaScript lesson/player tests. [CI run 51568714569](https://github.com/immoazzem/Seerahpori/actions/runs/51568714569) at exact head `24c408604c367e20b063777ca545b461db387731`, host job `159381788936`.
- Existing API 35 Android emulator workflow passed actual APK/instrumentation compilation, in-place debug update from the 0.4.0 source with preserved synthetic data (seed/verify invocations), synthetic WebView lesson controls, PDF reader/export, and native playback of an existing public preview saving at least five seconds for the correct lesson. All five invocations returned `OK (1 test)`; reader job `159381788538`. Standard public runners only. No user credentials, paid media, private data, signed release or distribution.
- This is a successful synthetic and public preview regression, not live Android discovery networking, purchased class access, physical phone evidence or the owner's signing identity.

## Next gate

Next verify native live catalog/detail/help networking on Android, guest and account-state separation, purchased playback with authorized test access, and same-owner-signer upgrade before release. PUB-02 and PUB-07 move Planned → Partial, PUB-03/04 remain Partial. All 83 rows retained. Keep v0.4 installed.
