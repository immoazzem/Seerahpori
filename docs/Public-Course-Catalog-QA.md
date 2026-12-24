# Public course catalog QA (24 December 2026)

Isolated source milestone based on the bookstore QA branch at `ac3480177345aecacfedafcd94b66c6f7958c569`.

## Actual public website observations

Only public, anonymous GET requests were used. `https://www.seerahpori.com/quiz` returned a public setup form with 4 difficulty levels (mix, easy, medium, advanced), 3 lengths (10, 20, 50), and required name, country/phone, and email. Its visible explanation says the attempt will be added to an existing account by phone or email, or a new account will be created. The actual start uses a POST. No form was submitted, account linked, question bank retrieved, score generated, or real attempt created. QUI-01 and QUI-02 remain Web. No server action IDs or form tokens are stored here.

`https://www.seerahpori.com/courses` returned 3 current public course cards and 1 bundle card. Two courses advertise categories via the observed category links. All four cards expose displayed price and original price fields. No price, description, checkout state, account identifier or question content is bundled in the application.

## Implemented

- Current native Home / All courses entry opens the public catalog, separate from enrolled courses and the existing free preview guides.
- Fresh anonymous GET to exactly the first-party catalog URL, with no redirects and a bounded response. Reject unexpected markup rather than falsely claiming the catalog is empty.
- Native course and bundle cards, title/category search and locally derived categories, displayed price/previous price/offer and unknown price state. Never infer free status or ownership.
- Strict canonical course/bundle detail allowlist, no query, fragment, credentials, alternate port, checkout/auth paths or nested action path. The official detail page opens only on an explicit tap. Checkout, registration, purchases, claims and enrollment are not implemented here; no automated handoff with data submission.
- Existing classroom, player, sign-in, private shelf and package identity unchanged. No APK published.

## Host QA

Exact course parser and six synthetic Kotlin/JUnit tests were run using Kotlin 2.0.21, Jsoup 1.24.1 and JUnit 4.13.2 with the existing Course model. Red: 6/6 failed against a deliberately unimplemented adapter. Green: 6/6 new tests plus 6/6 existing public bookstore tests pass. Separate fresh public HTML was fetched and parsed by the compiled course parser: 3 course cards + 1 bundle, 4 unique canonical URLs, all four prices present, two categorized course cards. The temporary HTML was deleted after verification. Native Compose synthetic UI regression added but not executed: no configured Android SDK, Gradle or Android runtime was available. Android network transport is not claimed.

## Remaining

- Android unit/lint, catalog navigation, guest and signed-in separation, click handling, and public playback/same-signer installed upgrade; do not distribute a new APK first.
- Provider-supported native public course detail, full category list/filters and real account entitlement/purchase state. PUB-03 remains Partial. Native practice start/grade remains blocked on verification of an authorized non-production round trip with account rules. Continue with safe read-only discovery and student routes while maintaining the existing v0.4 install.
