# Website feature coverage

**0.5.0 test build · 22 December 2026**
This register tracks 83 user tasks across guest, signed-in and entitled accounts. The tasks differ in size. A count of rows is not a percentage of website parity. See [verification](Verification.md) for the actual test results.

| Status | Meaning |
| --- | --- |
| Native | An Android screen or control implements the main task. Real-device and account checks can still be open. |
| Trial | Native controls are connected to an observed website form. The full account round trip still needs verification. |
| Partial | Only part of the website task is implemented. |
| Web | The app offers a link to the website for this task. |
| Planned | No dedicated app flow is available. |

## Lesson-tool safety QA (24 December 2026)

The confirmation-guard QA branch keeps the 0.5.0 trial controls and the existing playback path. Attachment upload now requires one native-staged File identity, matching MIME, size and attempt ID; unexpected or incomplete media and preview-only states fail closed. Quiz grading checks the visible reviewed progress/selection, and a retake checks the reviewed result. The 23 lesson-tool host tests and four unchanged player-adapter tests passed. Android instrumentation has been updated but not run for this branch. Live uploads, grading, retakes and real account reconciliation remain unverified; the status rows below do not advance. See [confirmation-guard verification](Lesson-Tool-Guard-QA.md).

## Public bookstore source milestone (24 December 2026)

The public catalog is now connected to native screens from Home and Library on an isolated QA branch. It uses anonymous, first-party public HTML, with local search and book metadata/price/contents screens. Public and owned books stay separate. The website publishes more books than the older inventory; no static book list or paid text is bundled. See [public bookstore verification](Public-Book-Catalog-QA.md). The two entries LIB-04 and LIB-05 move from Web to Partial; Android UI, current offer/ownership behavior and the richer catalog details need verification before counting them as completed.

## Public course discovery source milestone (24 December 2026)

The anonymous public catalog now has a native read-only browse/search/category screen from Home, including separately identified bundles and current displayed price metadata. The existing free lesson guides and owned courses were not replaced. PUB-03 moves from Web to Partial, not complete: Android build/transport, the official detail hand-off and entitlement state need verification. The observed guest quiz start form creates or links an account using name, mobile and email; no real attempt was started. See [public course discovery QA](Public-Course-Catalog-QA.md).

## Public policy and practice preview milestone (24 December 2026)

Native read-only previews cover the current public privacy, terms and refund policies, and the published public quiz setup options, with explicit official handoffs. No quiz is started in-app; the account warning is retained, and no personal details or form tokens are collected. PUB-11, PUB-12 and QUI-01 move to Partial. See [public policy and practice QA](Public-Policies-Practice-QA.md). Full interactive practice and actual refund/account operations remain unverified.

## Public workshop, gifts and scholarship discovery milestone (24 December 2026)

The native Home now opens four exact public routes: workshops, gifts, and scholarship give/receive. Workshop currently has an explicit live empty state; unfamiliar populated layouts fail closed. Gift cards retain current published offers/prices without checkout identifiers. Scholarship tabs read the published choices/share/seat/price metadata. No eligibility is inferred and no application, gift checkout, financial transaction or enrollment is submitted. PUB-09, BUY-07, SVC-01 and SVC-03 move to Partial. See [discovery QA](Public-Discovery-QA.md).

## Per-learner scholarship cost breakdown (31 December 2026; QA only)

The [native scholarship comparison](Native-Scholarship-Cost-Breakdown-QA.md) distinguishes regular price, scholarship cost and the learner’s explicit contribution. Both anonymous live campaigns and the initial controlled Home-to-preview journey matched. The post-Refresh guest witness timed out and is not qualified; SVC-02 stays Partial.

## Next checks

1. On a test account, verify the account note survives a reload, the device note stays local and the correct lesson receives the note.
2. Confirm a homework receipt, teacher reply and quiz grade. Interrupt each operation and check for duplicates before retrying.
3. Compare progress on the dashboard, classroom and a second device. Keep locally saved positions separate from course completion.
4. Add public practice and live discovery, then gated purchases and student services. Keep provider-controlled sign-in and payments within their supported flows.

## Keep working across updates

| ID | User task | Status | Current behavior or next check |
| --- | --- | --- | --- |
| BASE-01 | Install over the current app | Native | Same application ID. Verify the previous signature and a higher version code before sharing each APK. |
| BASE-02 | Home, Saved and Settings | Native | Home, Saved and Settings remain available with or without a course. |
| BASE-03 | Curriculum search and navigation | Native | Search by name or class number, switch modules and move between classes. The [public full-outline gate](Native-Public-Preview-Outline-QA.md#cumulative-outline-qualification) passed on API 35: system Back and visible close returned to the same paused guest lesson; a revalidated free sibling opened idle. Not released or verified on a physical S24. |
| BASE-04 | On-device bookmarks and notes | Native | Device notes stay on the phone. Never reuse their text as a draft for an account note. |
| BASE-05 | Recent lesson and resume seconds | Partial | Public preview offsets stay on the phone; private local recent/offset lasts for the current verified app session only. Legacy unscoped history remains preserved but hidden; use provider-backed Continue after reauthentication. [Account-isolation QA](Native-Account-Isolation-QA.md). [Guest native resume, background and reopen](Native-Public-Playback-Resume-QA.md). |
| BASE-06 | বাংলা and English interface | Native | Switch interface language. The site controls the language of course content. |
| BASE-07 | Working Android video path | Native | The Android player uses the provider’s SDK. Recheck video and audio on a purchased class. |
| BASE-08 | Fallback, loading and retry | Native | Keep the media fallback and recovery controls for stalled and failed streams. |
| BASE-09 | Clear session and preserve local study data | Native | Clearing this phone’s session retains local notes and bookmarks. |

## Account and dashboard

| ID | User task | Status | Current behavior or next check |
| --- | --- | --- | --- |
| ACC-01 | Phone or email sign-in | Partial | Provider-hosted sign-in is available. Check recovery, invalid codes and account switching. |
| ACC-02 | Google sign-in | Planned | Confirm a supported Google sign-in flow and return to the intended class. |
| ACC-03 | Student home | Partial | Home shows enrolled courses, progress and recent study. [Native Home enrollment evidence QA](Native-Home-Enrollment-Evidence-QA.md) distinguishes an inconclusive or filtered list from an explicit account-wide absence. [Pending account checks](Native-Pending-Account-QA.md) show noninteractive progress on Home and avoid guest-only prompts in Settings and the free guide until sign-out is confirmed. Actual unentitled-account wording and live enrolled networking remain unverified. |
| ACC-04 | Ten signed-in destinations | Partial | Courses, grouped account library, quizzes, rankings, profile, scholarship requests, signed-in gift choices, affiliate introduction and explicit-empty one-to-one availability have native views. Other student-service flows remain. |
| ACC-05 | My courses · আমার কোর্স | Native | See courses with Ongoing and Completed filters, then continue the selected course. [Progress evidence QA](Native-Course-Progress-Evidence-QA.md): a recognized course without reliable lesson counts stays in All; Home does not invent a completed count. [Duplicate enrollment QA](Native-Duplicate-Enrollment-Evidence-QA.md): visible copies must agree independently on progress and Continue; a mixed-action card cannot add an enrollment. Actual account progress still needs a read-only comparison. |
| ACC-06 | Course WhatsApp groups | Partial | Show eligible group invitations and hand off to WhatsApp. Test expired invitations. |
| ACC-07 | Account summary and restrictions | Native | Read the profile summary. Reveal masked contact details only on request. |
| ACC-08 | Update account information | Partial | Signed-in native Profile previews only the provider-advertised editing options and locked login identifier; no editor, validation, save or account change. [Profile QA](Native-Profile-Options-QA.md). |
| ACC-09 | Server logout and reauthentication | Partial | Local session clearing and new account-read generation prevent old cached private metadata being re-rendered. Private resume checkpoints are session-only; device bookmarks/notes remain. Confirm actual server sign-out and account transitions. [Account-isolation QA](Native-Account-Isolation-QA.md). |

## Classroom

| ID | User task | Status | Current behavior or next check |
| --- | --- | --- | --- |
| CLS-01 | Continue and lesson context | Native | Continue the selected course at its server-provided lesson and show the current module. |
| CLS-02 | Curriculum, statuses and badges | Native | Read modules, completed classes and homework markers. In the [cumulative guest check](Native-Public-Preview-Outline-QA.md#cumulative-outline-qualification), Android showed the published 9-module, 62-class outline. Locked reference rows were inert; public links were distinguished from access rights. No enrollment-only class was opened. The free-class full outline now shows and filters [individually published homework labels](Native-Public-Homework-Outline-QA.md); other badge types and the third ordinary catalog route remain unverified. |
| CLS-03 | Lesson-specific tools | Trial | Use only controls advertised for this class. Compare a lesson with a quiz to one without it. |
| CLS-04 | Playback controls | Native | Play, pause, skip ten seconds, change rate or resume from the saved position. |
| CLS-05 | Remaining video controls | Partial | Public previews support scrubbing, fullscreen, [explicit Android PiP](Native-Classroom-Picture-in-Picture-QA.md) and [per-lesson volume with mute/restore](Native-Classroom-Lesson-Volume-QA.md). The phone’s media volume is unchanged. [Quality input/output mismatch](https://github.com/immoazzem/Seerahpori/blob/316f26ac9ed72226564f140678d1f89764035e86/docs/Native-Classroom-Quality-Selection-QA.md), physical-phone behavior and account playback remain open. |
| CLS-06 | Website completion and resume | Partial | Refresh the server’s completed count without rebuilding the player. Automatic completion from Android playback is unverified. |
| CLS-07 | Resources and document preview | Native | Pause the lesson, open a supported PDF and return to the selected lesson. |
| CLS-08 | Permitted document downloads | Native | Offer a save action for eligible files and keep the provider’s sharing restrictions. |
| CLS-09 | Separate private account notes | Trial | Load private account notes separately from device notes. Verify populated and empty lists. |
| CLS-10 | Create and reconcile private notes | Trial | Check text length and ask for confirmation. Compare the returned entry with a fresh read in a test account. |
| CLS-11 | Homework prompt and status | Trial | Read the assignment, status and available answer controls. Check previously submitted and graded work. |
| CLS-12 | Text and link answers | Trial | Support text and a validated link where offered. Exercise text-only, link-only and combined answers. |
| CLS-13 | Photo and audio homework | Trial | Offer one supported image or recording when the form exposes the corresponding input. Require the verified staged file; preview-only handling is blocked pending a supported website protocol. Check real upload receipts and device recorders. |
| CLS-14 | Submit homework and check the result | Trial | Require confirmation and block immediate retries after an uncertain response. Verify an interrupted upload with a test account. |
| CLS-15 | Questions to the teacher | Partial | Present the question thread and text composer. Check voice and image questions separately. |
| CLS-16 | Send a question and read replies | Trial | Confirm before sending text. Verify teacher replies, message history and delivery after relaunch. |
| CLS-17 | Live-class entries | Partial | The live module appears in the outline. Verify scheduled, joinable and recorded sessions. |

## Practice, course quizzes and rankings

| ID | User task | Status | Current behavior or next check |
| --- | --- | --- | --- |
| QUI-01 | Public practice setup | Partial | Native local selection of published difficulty and length, initialized from the two actual selected controls. The optional publisher facts list is separate from the question count selected for one quiz. The account warning remains visible. Official handoff opens the bare setup page (choices are not transmitted); quiz start, identity linkage and play remain unverified. See [practice setup QA](Native-Public-Practice-QA.md). |
| QUI-02 | Public play, score and correct answers | Web | Test answer navigation, scoring, corrections and restart without mixing practice with course marks. |
| QUI-03 | Course quiz hub | Native | Native enrolled summary, displayed progress/stats and next quiz metadata. Explicit listed-lesson and separate ranking controls; unknown/completed or unconfirmed entitlement states fail closed. No graded attempt verified. [Quiz overview QA](Native-Enrolled-Quiz-QA.md). |
| QUI-04 | Course question controls | Trial | Read the active question and answer choices. Support numbered jumps, Previous and Next when enabled. |
| QUI-05 | Grading and retake rules | Trial | Require confirmation with a matching visible reviewed snapshot for grading/another attempt. Verify the actual grade, corrections, previous-answer persistence, attempts and updated scores. |
| QUI-06 | Rankings by course and period | Native | Native course/period controls, provider-selected period, personal status, separate podium and full list. The provider’s overview link returns to native Quizzes without opening an attempt. Read-only unranked learner verified; other layouts are unverified. [Leaderboard QA](Native-Enrolled-Leaderboard-QA.md). |

## Library and bookstore

| ID | User task | Status | Current behavior or next check |
| --- | --- | --- | --- |
| LIB-01 | My e-books | Native | Native observed owned e-book section separated from public offers, printed orders and more books; fresh owned membership gate. Synthetic empty and A/B states checked; actual account reader not exercised. [QA](Native-Account-Bookshelf-QA.md). |
| LIB-02 | E-book reader | Native | Existing native PDF reader only for explicit provider controls after fresh owned access. Unsupported reader layout directs to the revalidated official handoff; actual paid reader remains unverified. |
| LIB-03 | Download and print a permitted book | Partial | Save or print where the provider offers that action. Test additional entitlements and restricted files. |
| LIB-04 | Public book shelf | Partial | Native read-only public catalog with title/subtitle/author/format search, separate from the owned shelf. Guest Home navigation and live anonymous shelf verified on API 35 ([QA](Native-Public-Book-Details-QA.md)); the [shelf-wide format and delivery guide](Native-Book-Shelf-Format-Guide-QA.md) and withdrawal on Refresh passed the targeted API 35 Robolectric guest journey; this withdrawal has not been verified on a device. Ownership-specific actions remain separate. |
| LIB-05 | Book information and contents | Partial | Native public title, subtitle search, author/publisher, formats, price cards, table of contents and advertised description, highlights, author bio and paired specifications. See [book details QA](Native-Public-Book-Details-QA.md). For long tables the guest can now [show or hide the publisher’s additional chapters](Native-Public-Book-Contents-QA.md) without opening the book, then continue to related titles. The native catalog also opens listed [related titles](Native-Related-Books-QA.md) and restores the previous detail and search on Back. The native screen also [displays first-party, format-specific offer and access notes](Native-Book-Format-Terms-QA.md); an [edition-specific coupon prompt](Native-Book-Format-Coupon-QA.md) is shown as a read-only notice. Actual ownership, fulfilment and signed-device acceptance remain unverified. |
| LIB-06 | Claim a free e-book | Partial | Native read-only account free-offer listings and public details, no claim submitted or entitlement inferred. The [free e-book price-preview prototype](Native-Free-Book-Claim-Summary-QA.md) passed parser checks and two fresh API 35 host guest journeys, including withdrawal and Back. The earlier unlabelled timeout did not reproduce; physical-device/live guest behavior is unverified. Claim/reconciliation still requires a separate safe test. |
| LIB-07 | Printed order history | Partial | Native observed explicit printed-order empty state. Unknown populated layout remains unverified; no order record or purchase invented. |
| LIB-08 | Printed purchase and delivery | Planned | Separate printed books from digital access and check address, delivery and fees. |

## Public discovery

| ID | User task | Status | Current behavior or next check |
| --- | --- | --- | --- |
| PUB-01 | Home and learning approach | Partial | Native public guide with a live introduction, topics, site-reported figures, learning challenges, method, vision and deduplicated learner comments. Both [section-specific catalog actions](Native-Public-Guide-Intro-Consolidation-QA.md) now return to the same reading position. Guide opens native catalog/practice/help; optional intro video stays on the official page. [Source and QA](Public-Learning-QA.md). |
| PUB-02 | Help, FAQ and contact | Partial | Native public homepage FAQ and support-team telephone/address, direct explicit dialer and WhatsApp app chooser (no auto-call or message), graceful official-site fallback. [Public support QA](Public-Support-QA.md). Real support communications are not tested. |
| PUB-03 | Live course catalog | Partial | Native course and bundle list with title search inside first-party category pages, published counts, separate bundle totals and back navigation. A published course-header category now opens its verified native list and Back restores the previous detail and catalog search ([round-trip QA](Native-Course-Header-Category-QA.md)). Publisher-provided course and bundle descriptions can be compared natively before opening details; [card-summary QA](Native-Public-Catalog-Summaries-QA.md) covers live prices/offers, disclosure, and the search/category return path. Real-account entitlement differences remain unverified. [Category QA](Public-Course-Categories-QA.md). |
| PUB-04 | Course details and outline | Partial | Native public title, overview paragraphs, named instructor biographies, benefits, price, modules and FAQs. [Course reading QA](Native-Course-Overview-Instructors-QA.md). The current course’s own [coupon-entry notice](Native-Course-Coupon-QA.md) has an explicit official-course-page handoff, separate from enrollment. A currently advertised and independently catalogued related bundle opens natively and Back restores the original course. The [primary free-class shortcut](Native-Course-Primary-Preview-QA.md) opens only a currently advertised, app-supported lesson on that same course. From a currently supported free lesson, the [native course-information reader](Native-Preview-Course-Details-QA.md) also opens the verified parent course and returns to the same paused guest player. Home’s three free-course guides now open the same course’s [native public details and return to the same lesson-list position](Native-Free-Guide-Course-Details-QA.md), without treating the guide as enrollment. From an ordinary course fee, the [native refund-policy reader](Native-Course-Refund-Policy-QA.md) returns to the same fee and catalog search. [Public per-class homework labels](Native-Public-Homework-Outline-QA.md) are visible on the guest curricula. An [uninterrupted Android guest visit](Native-Sequential-Course-Homework-QA.md) checked all three ordinary outlines (143 rows), the 58-row Seerah filter and the exact search/card after each Back; the historical timeout’s cause remains unknown. From the catalog detail, a guest can now [find a class by title or number and filter free classes](Native-Catalog-Outline-Finder-QA.md), a local Android convenience using the published outline rather than a verified website search control. Paid access and enrollment are unverified. [Related bundle QA](Native-Course-Related-Bundle-QA.md). |
| PUB-05 | Free preview | Native | The existing catalog includes 20 free lessons. The [course-header shortcut](Native-Course-Primary-Preview-QA.md) opens a currently advertised public lesson in the native classroom; Android Back restores the course and its catalog search. Recheck availability as the site changes. |
| PUB-06 | Timed promotions and coupons | Partial | The [ordinary course fee card](Native-Ordinary-Course-Offer-QA.md) displays its own verified deadline in Bangladesh time, withholds expired or unverifiable promotional prices, and leaves untimed courses untimed. The separate native reader for the verified public campaign shows its own offer, published deadline, expired/unknown states and an official coupon handoff; both the referring bundle and ordinary courses report their own observed price-card controls independently. No coupon submitted, eligibility checked or final checkout quote requested. [Campaign](Public-Campaign-QA.md) · [Bundle](Native-Bundle-Coupon-QA.md) · [Course](Native-Course-Coupon-QA.md). |
| PUB-07 | Bundle detail | Partial | Native publisher-attributed bundle introductions ([QA](Native-Bundle-Introductions-QA.md)), a separately verified [coupon-entry notice](Native-Bundle-Coupon-QA.md), read-only metadata, included books verified against the public book catalog, and a distinct campaign with its own terms. A linked bundle can also be reached from an ordinary course without replacing the course/search history. The [published comparison](Native-Bundle-Price-Comparison-QA.md) has now passed [API 35 guest search, detail, system Back and controlled withdrawal on Refresh](Native-Bundle-Refresh-Loader-QA.md); removing the labeled figures preserves the separate generic fee card. Eligibility, ownership and checkout are not verified. [Bundle books](Native-Bundle-Books-QA.md) · [Course to bundle](Native-Course-Related-Bundle-QA.md). |
| PUB-08 | Promotional landing page | Partial | The exact published Quran course campaign opens natively from its referring bundle, with its own benefits, ebook titles, safe preview and separate pricing. Its [native searchable campaign curriculum](Native-Campaign-Curriculum-QA.md) distinguishes campaign labels from independently verified public classroom links. Its [native campaign e-book descriptions](Native-Campaign-Book-Details-QA.md) read the separately published dialog metadata without opening an e-book. Its [native course guide](Native-Campaign-Learning-Guide-QA.md) covers the published introduction, features, outcomes, visible instructor, intended audience and independently expandable questions. The [instructor disclosure](Native-Campaign-Instructor-QA.md) rechecks the exact public profile on tap. The public campaign introduction has [provider-authorized per-video volume](Native-Public-Guide-Intro-Consolidation-QA.md); the phone media volume is unchanged. Other campaign layouts, account-specific offers and redemption are not verified. [Campaign QA](Public-Campaign-QA.md). |
| PUB-09 | Workshop catalog | Partial | The [native empty-versus-unverified reader](Native-Workshop-Listing-Visibility-QA.md) distinguishes the visible publisher notice from a hidden or unrecognized workshop listing on Refresh. No live populated or archived cards have been verified; no enrollment or attendance. |
| PUB-10 | Workshop enrollment and attendance | Planned | Check eligibility, event times, attendance and access after enrollment. |
| PUB-11 | Privacy and terms | Partial | Native anonymous policy reader with ordered sections, explicit official source links and [verified policy-to-policy navigation](Native-Policy-Reader-Navigation-QA.md). A linked document is rechecked before display, and Back restores the earlier reading position. Account-related operations remain untested. |
| PUB-12 | Refund guidance | Partial | Native anonymous refund guidance, [links to the publisher’s other policies](Native-Policy-Reader-Navigation-QA.md) and an explicit official-page handoff. An ordinary public course now links its [verified native refund reader](Native-Course-Refund-Policy-QA.md). No request is initiated; individual refund eligibility or outcomes are not verified. |

## Purchases and gifts

| ID | User task | Status | Current behavior or next check |
| --- | --- | --- | --- |
| BUY-01 | Course checkout | Planned | The [native guest account-access guide](Native-Course-Enrollment-Access-Guide-QA.md) previews the publisher’s mobile and overseas email sign-in instructions before enrollment. It accepts no personal details. Actual checkout, existing-account reconciliation, payment and access remain unverified. |
| BUY-02 | Bundle checkout | Planned | The [native guest order summary](Native-Bundle-Guest-Order-Summary-QA.md) checks the listed bundle price, discount and total against the publisher’s anonymous summary; it is not a personal quote. Duplicate ownership, eligibility, payment and entitlement remain unverified. |
| BUY-03 | E-book checkout | Planned | Distinguish owned titles, free claims, paid digital books and print orders. |
| BUY-04 | Apply a coupon | Planned | Check invalid and expired codes, removal and server-confirmed totals. |
| BUY-05 | Hosted payment and return | Planned | Use the authorized payment provider and verify order status on return. |
| BUY-06 | Pending, failed and duplicate transactions | Planned | Reconcile pending, cancelled and failed payments before offering another attempt. |
| BUY-07 | Public gift selection | Partial | Native public gift titles, descriptions, displayed prices and [per-course learning highlights](Native-Gift-Course-Highlights-QA.md). Each offer’s own public topics can be expanded and collapsed on the guest shelf; all three observed course offers have a separately verified [native ordinary course detail and return to Gifts](Native-Gift-Course-Details-QA.md), distinct from the [recipient-facing card preview](Native-Public-Gift-Card-QA.md). The [publisher’s shelf-wide delivery notes](Native-Gift-Delivery-Information-QA.md) are shown separately from the course offers; this is not a receipt. No recipient data, entitlement inference or transaction. |
| BUY-08 | Gift checkout | Partial | [Native course gift-card preview](Native-Public-Gift-Card-QA.md): edit an optional local greeting, inspect the selected course and posted gift price, and return to Gifts. No recipient or sender identifiers, final checkout quote, order, payment or delivery. |
| BUY-09 | Signed-in gift composer | Partial | Native signed-in course choices and displayed current/previous prices. Selection is a local preview only; recipient, message, delivery and checkout stages are unverified. [Signed-in gift QA](Native-Signed-In-Gift-QA.md). |
| BUY-10 | Delivery and recipient access | Planned | Verify receipt, access, an already-owned product and failure recovery. |

## Scholarships, affiliates and sessions

| ID | User task | Status | Current behavior or next check |
| --- | --- | --- | --- |
| SVC-01 | Choose a scholarship to give | Partial | The real native Give shelf showed [three current steps and both course cards](Native-Scholarship-Current-Campaigns-QA.md). The official course campaigns use different sponsorship terms from the older estimate screen; neither was treated as that calculator. No contribution is initiated. |
| SVC-02 | Sponsor by count or amount | Partial | [Historical count/budget estimates](Native-Scholarship-Estimate-QA.md) do not apply to the [current campaign pages](Native-Scholarship-Current-Campaigns-QA.md): different presets and one-learner default, no advertised budget mode, Quran Shikhi donor share ৳250 at the check. No current native campaign calculator, final charge or payment. |
| SVC-03 | Choose a scholarship to receive | Partial | [Independent live guest Android verification](Native-Scholarship-Current-Campaigns-QA.md): Home → Scholarships → Receive showed the three ordered steps and two preparation actions. Back returned to Home; no action was opened. The [existing native preparation reader](Native-Scholarship-Application-Guide-QA.md) is separate from the shelf and from an actual application or eligibility decision. |
| SVC-04 | Application step one | Planned | First-step requirements can be inspected, but the [preparation guide](Native-Scholarship-Application-Guide-QA.md) takes no personal details, runs no applicant-specific validation and sends nothing. The actual application step is still planned. |
| SVC-05 | Education, Seerah background and consent | Planned | Verify the gated steps and consent text using a test profile. |
| SVC-06 | My scholarship requests | Partial | Signed-in Home shows the provider’s explicit no-request state and a native, read-only scholarship Receive preview. Other request states are labeled unverified; no application is sent. [Scholarship requests QA](Native-Scholarship-Requests-QA.md). |
| SVC-07 | Full or partial award | Planned | Check partial payment and full access for each type of award. |
| SVC-08 | Affiliate introduction | Partial | Native observed pre-application information: dynamic terms, how-it-works, displayed commissions and FAQ. No personal eligibility or approved status inferred. [QA](Native-Student-Services-QA.md). |
| SVC-09 | Affiliate application | Planned | Test the application and document requirements using synthetic data. |
| SVC-10 | Links, referrals, balance and payouts | Planned | Verify referral attribution, balances and payout states with an eligible test account. |
| SVC-11 | One-to-one session availability | Partial | Native observed explicit-empty availability, explanation, guidance and native course navigation. Active slots, time zones and booking remain unverified. [QA](Native-Student-Services-QA.md). |
| SVC-12 | Choose a slot, book and join | Planned | Verify slot conflicts, confirmation, cancellation and joining without double booking. |

## Public bundle → included book (QA)

Quran bundle cards can now lead to a current public offer inside the native app. Back restores the bundle and course search. This is discovery, not ownership or a verified acquisition. No task is promoted; see [bundle book navigation QA](Native-Bundle-Books-QA.md).

## Public course introduction (QA)

[Native introduction and limits](Native-Course-Introduction-QA.md): separate from the free classroom preview and explicitly invoked. PUB-03/PUB-04 remain Partial; do not infer full parity, Android release or physical-device verification.

The ordinary course fee card's [publisher payment-methods notice](Native-Course-Payment-Notice-QA.md) is read-only, distinct from checkout and from coupon entry. PUB-04 remains Partial; BUY-01 and BUY-05 remain Planned. No change to the 83-row status counts.

## Public sponsorship estimates (26 December 2026, isolated QA)

SVC-02 moves from Planned to Partial after the native Give → estimate → Back journey. Register at that checkpoint: **83 tasks = 20 Native, 35 Partial, 17 Planned, 10 Trial, 1 Web**. Estimates are read-only. Sponsorship completion, real-account workflows and physical-phone behavior remain unverified; see [the qualification and its limits](Native-Scholarship-Estimate-QA.md).


## Public course gift cards (26 December 2026, isolated QA)

BUY-08 moves from Planned to Partial after the native Home → Gifts → compose a recipient-facing card → Back journey for current public courses. Updated register: **83 tasks = 20 Native, 36 Partial, 16 Planned, 10 Trial, 1 Web**. This does not send or buy a gift. See [the three actual offers, cumulative tests and remaining limits](Native-Public-Gift-Card-QA.md).
