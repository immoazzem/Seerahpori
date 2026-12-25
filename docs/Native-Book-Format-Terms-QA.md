# Public book formats and published terms (QA branch)

**Status: partial native parity, not a release.** From Home → Books → a public title, a learner now sees the savings and access/delivery note actually printed with each available format, next to its price. If the provider supplies none, the app shows none. Notices shared by a price card appear separately; they are not duplicated as promises for individual editions. The official page handoff remains explicit. Displayed information cannot confirm a purchase or ownership.

The public HTML inspection on 25 December 2026 found per-format savings and differing post-payment or free-acquisition notes on one paid and one free e-book. The catalog observed at that point had **e-book listings**; no live print-delivery, fulfilment, checkout or claim was tested. Tests model multiple editions and scoped delivery text with synthetic data, without inventing or publishing terms for actual offers.

Local baseline: two newly added JVM regressions failed in the old parser (multiple visible offers collapsed into one; savings and access text missing). Updated source: 15 focused JVM checks and 27 existing JS checks pass. The workflow retains the prior related books / account / classroom / reader / playback suite and adds one native Home → Books → terms journey on both host and API 35, plus live read-only comparisons of published terms on a paid and a free listing. Hosted results are listed below.

No account login, claim, order, coupon, charge, link-following in offer terms, reader contents or personal data. No main change, signing or release. LIB-05 remains Partial. The 83-task register stays 20 Native / 34 Partial / 18 Planned / 10 Trial / 1 Web.

## Verified on the public QA branch, 25 December 2026

Tested app source: [0879c3e4e7bfa866e5ca6b31a8bc683170035420](https://github.com/immoazzem/Seerahpori/commit/0879c3e4e7bfa866e5ca6b31a8bc683170035420). [Run 51725377412](https://github.com/immoazzem/Seerahpori/actions/runs/51725377412) finished successfully on both jobs.

- [Host 159901655126](https://github.com/immoazzem/Seerahpori/actions/runs/51725377412/job/159901655126): Android unit/Compose suite and release lint passed; the independent JavaScript suite passed all 27 checks.
- [API 35 emulator 159901655389](https://github.com/immoazzem/Seerahpori/actions/runs/51725377412/job/159901655389): 21 successful instrumented invocations, including the new native terms journey, actual anonymous catalog and paid/free offer comparisons, previous related detail / Back, debug upgrade, classroom, reader and public video.
- On a separate local real-source comparison, each of one paid and one free product had one format: its displayed savings, post-payment or free-access note, and both card-level notices exactly matched the independently selected public DOM. All 18 local focused parser checks including related products passed. No live physical-delivery offer was observed.

A separate remaining parity gap: the public Quran course bundle listed 14 included-book links when inspected. Those buttons still hand off to the website. They can open currently listed, safe public product pages in the native book view and return to the same bundle position, without implying purchase, eligibility, or ownership. This is not yet implemented by this commit.
