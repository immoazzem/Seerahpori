# Current scholarship campaigns and the native Receive shelf

**30 December 2026.** The current Give links do not offer the same two-mode estimator as the older sponsorship pages. The native app deliberately leaves that estimator unavailable. This checkpoint changes tests and documentation only.

## What each current destination offered

Between **19:35:31 and 19:36:02 in Dhaka**, anonymous, no-cache GETs returned HTTP 200, no-store HTML at the exact [Give shelf](https://www.seerahpori.com/scholarship), [Receive shelf](https://www.seerahpori.com/scholarship?tab=apply), and both current Give-card destinations. No redirects were followed. On both campaign pages the canonical path matched the Give link. The initial public selection offered six learner counts (1, 5, 10, 25, 50, 100), a custom **count**, and a summary for **one** learner. It did not advertise an arbitrary-taka budget mode.

| Current campaign | Donor per learner | Publisher per learner | Initial donor total |
| --- | ---: | ---: | ---: |
| [Seerah Shikkha](https://www.seerahpori.com/scholarship/course/seerah-shikkha) | ৳375 | ৳495 | ৳375 |
| [Quran Shikhi](https://www.seerahpori.com/scholarship/course/quran-shikhi) | ৳250 | ৳250 | ৳250 |

The [older comparison](Native-Scholarship-Estimate-QA.md) used a default of ten, different presets, a budget mode, and a ৳435 donor share for Quran Shikhi. Current figures are the publisher's initial display, not verified charges. No selection, identity field, application or payment control was used on either campaign; no private data or raw page was included in CI.

## Independent checks

* The unchanged Kotlin discovery reader matched all three independently extracted steps, in order, on each fresh shelf. It offered 0/2 historical estimators on Give and 2/2 native preparation guides on Receive. Both actual campaign documents failed the historical estimator contract, **even after changing just their document location to the old path in memory**. Removing a URL check would not establish the old terms.
* Fourteen focused Kotlin/JUnit checks passed locally (shelf steps, estimate contract and Give-card identity). In a disposable negative control, changing only the estimator URL pattern to accept both path families failed the **new** test; the two earlier tests in that identity class still passed. With the actual parser, a matched historical synthetic card retained its estimate, the identical card at the new path had none, and explicitly requesting a new campaign as an old estimate caused zero catalog or detail reads.
* The independent Receive instrumentation starts from the real guest Home, enters Scholarships and selects Receive without checking or opening a Give action. A separate live Give test preserves the original Give → Receive → Give route and checks representative cards against their actual titles and published prices. Historical Give links, when present, must still show their native action; current campaign links must not masquerade as those estimators. Unknown link families fail the test, rather than being silently accepted.
* Controlled host diagnostics name each action/wait, record callback starts and returns and report whether the original predicate actually queried the semantic tree. They add no retry, extra UI query or deadline extension. On this source the controlled catalog deadlines are **20 seconds**, final Home is **8 seconds**, and the anonymous HTTP timeout is **15 seconds**. No production setting changed.

## Qualification

Isolated branch `qa/scholarship-current-routes`, from [prior partial proof `8615db82bca442cf6c660136605006c8576611e1`](https://github.com/immoazzem/Seerahpori/commit/8615db82bca442cf6c660136605006c8576611e1). [Product `463b2b03a3df008ec5c8a54ef43223976510dae2`](https://github.com/immoazzem/Seerahpori/commit/463b2b03a3df008ec5c8a54ef43223976510dae2) and [tested `4ff4d8bd634043b5ad00f08305c751a19abb057b`](https://github.com/immoazzem/Seerahpori/commit/4ff4d8bd634043b5ad00f08305c751a19abb057b) have the same **88-file** `app/src/main` tree, `18e3c7a77ed908697c07e5d7456ae7bc13181266`. Only three test sources and one existing branch-specific workflow changed before the test. [Single public standard Ubuntu run 52760867759](https://github.com/immoazzem/Seerahpori/actions/runs/52760867759), [job 163300967967](https://github.com/immoazzem/Seerahpori/actions/runs/52760867759/job/163300967967).

**Overall: partial / red, no retry.**

* **Android API 35 x86_64: 5/5**. Both phases of the disposable v0.4.0 → v0.5.0 debug install-over passed with retained study data. The controlled native Home/shelf test passed all eight expected catalog reads, source changes and Back, with zero external handoffs. At **19:44 Dhaka**, the independent real guest Receive visit matched **three ordered steps** and the titles/prices of **two courses**; both preparation buttons were available and neither was opened. Android Back returned to Home. The separate real **Give → Receive → Give → Home** round trip passed too: each Give visit checked three steps and two campaign course cards without either historical estimate button; Receive checked three steps and both preparation buttons. No account, real sponsor interaction or application was needed.
* **Host: 440/441**, one failure, no errors or skips. The failure was localized on this run to the **first Give catalog wait after Home → Scholarships**, not parsing, Refresh, a later tab or Back. At its original 20-second expiry: **0 loader entries, 0 completed reads, no callback observed, 0 external handoffs**. The old predicate checks the read count before querying the UI; because the count never reached one, it made **zero semantics-tree observations**. This does not establish that there were zero UI roots: none were queried. It also does not establish precisely why Robolectric had not started the first callback, or retroactively identify the earlier run’s exact wait. There was no runtime retry.
* **JavaScript 27/27**, no skips; **release lint passed**. The job compiled the debug app/test and disposable baseline. **Zero uploaded artifacts.**

**Next bounded check:** in fresh host activities, compare the untouched predicate with a tree-synchronizing version using the same 20-second budget and exact expected callback count. Keep the receipt and all withdrawal/tab/Back assertions intact. Do not infer a product fix from the host timeout or enable the old estimator for current campaigns. A native current-campaign preview would be a separate **count-only** design requiring its own verified rules.

**Still Partial:** SVC-01, SVC-02 and SVC-03. No applicant eligibility, form submission, identity entry, checkout, payment, award, S24 run, owner-signed upgrade, merge, release, deployment or APK publication.

**Follow-up:** the [matched host synchronization witness](Native-Scholarship-Host-Sync-QA.md) reproduced the first historical timeout and separately qualified the corrected fixture and unchanged live Android journeys. The earlier run remains red; the new run is green.
