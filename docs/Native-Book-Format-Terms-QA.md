# Public book formats and published terms (QA branch)

**Status: partial native parity, not a release.** From Home → Books → a public title, a learner now sees the savings and access/delivery note actually printed with each available format, next to its price. If the provider supplies none, the app shows none. Notices shared by a price card appear separately; they are not duplicated as promises for individual editions. The official page handoff remains explicit. Displayed information cannot confirm a purchase or ownership.

The public HTML inspection on 25 December 2026 found per-format savings and differing post-payment or free-acquisition notes on one paid and one free e-book. The catalog observed at that point had **e-book listings**; no live print-delivery, fulfilment, checkout or claim was tested. Tests model multiple editions and scoped delivery text with synthetic data, without inventing or publishing terms for actual offers.

Local baseline: two newly added JVM regressions failed in the old parser (multiple visible offers collapsed into one; savings and access text missing). Updated source: 15 focused JVM checks and 27 existing JS checks pass. The workflow retains the prior related books / account / classroom / reader / playback suite and adds one native Home → Books → terms journey on both host and API 35, plus live read-only comparisons of published terms on a paid and a free listing. CI results are recorded separately after they finish.

No account login, claim, order, coupon, charge, link-following in offer terms, reader contents or personal data. No main change, signing or release. LIB-05 remains Partial. The 83-task register stays 20 Native / 34 Partial / 18 Planned / 10 Trial / 1 Web.
